package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.entity.AssetLocation;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.exception.*;
import com.antlantconsult.immobilisation_backend.mapper.ImmobilisationMapper;
import com.antlantconsult.immobilisation_backend.repository.*;
import com.antlantconsult.immobilisation_backend.service.ImmobilisationService;
import com.antlantconsult.immobilisation_backend.service.MouvementService;
import com.antlantconsult.immobilisation_backend.util.DbSessionContextHelper;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import jakarta.persistence.EntityManager;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.StoredProcedureQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImmobilisationServiceImpl implements ImmobilisationService {

    private final ImmobilisationRepository immobilisationRepository;
    private final AssetLocationRepository   assetLocationRepository;
    private final GeoRefRepository         geoRefRepository;
    private final AnalyticRefRepository    analyticRefRepository;
    private final NatureRefRepository      natureRefRepository;
    private final FournisseurRepository    fournisseurRepository;
    private final PlanAmortissementRepository planAmortissementRepository;
    private final ImmobilisationMapper     immobilisationMapper;
    private final MouvementService         mouvementService;
    private final EntityManager            entityManager;
    private final DbSessionContextHelper   dbSessionContextHelper;

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    // ─── CREATE via stored procedure ─────────────────────────────────────────
    @Override
    @Transactional
    public ImmobilisationResponse createImmobilisation(ImmobilisationCreateRequest req, Integer userId) {
        String methodeAmortissement = validateAmortizationRequest(req);
        ResolvedCreationLocation resolvedLocation = resolveCreationLocation(req);
        String geoCode      = resolvedLocation.geoCode();
        Long locationId     = resolvedLocation.locationId();
        String analyticCode = normalize(req.getAnalyticCode());
        String natureCode   = normalize(req.getNatureCode());

        // Validation référentiels
        geoRefRepository.findByGeoCode(geoCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel géographique non trouvé: " + geoCode));
        analyticRefRepository.findByAnalyticCode(analyticCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel analytique non trouvé: " + analyticCode));
        natureRefRepository.findByNatureCode(natureCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel nature non trouvé: " + natureCode));
        if (req.getFournisseurId() != null) {
            fournisseurRepository.findById(req.getFournisseurId())
                    .orElseThrow(() -> new ResourceNotFoundException("Fournisseur introuvable: " + req.getFournisseurId()));
        }

        String barcodePrefix = trimToNull(req.getBarcodePrefix());
        if (barcodePrefix != null && barcodePrefix.length() > 20) {
            throw new BusinessException("Le préfixe de code barre doit faire maximum 20 caractères");
        }

        if (isPostgresDatabase()) {
            dbSessionContextHelper.setUserId(userId);
            return createImmobilisationPostgres(
                    req, userId, geoCode, locationId, analyticCode, natureCode, methodeAmortissement, barcodePrefix
            );
        }

        // Propagation du contexte utilisateur au trigger SQL
        dbSessionContextHelper.setUserId(userId);

        try {
            // ── Appel aligné à sp_create_immobilisation (13 IN + 3 OUT) ──
            StoredProcedureQuery sp = entityManager
                    .createStoredProcedureQuery("sp_create_immobilisation")
                    .registerStoredProcedureParameter("geo_code",              String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("analytic_code",         String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("nature_code",           String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("libelle",               String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("date_acquisition",      Date.class,       ParameterMode.IN)
                    .registerStoredProcedureParameter("valeur",                BigDecimal.class, ParameterMode.IN)
                    .registerStoredProcedureParameter("taux_amort",            BigDecimal.class, ParameterMode.IN)
                    .registerStoredProcedureParameter("methode_amort",         String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("fournisseur_id",        Integer.class,    ParameterMode.IN)
                    .registerStoredProcedureParameter("description",           String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("location_id",           Long.class,       ParameterMode.IN)
                    .registerStoredProcedureParameter("created_by",            Integer.class,    ParameterMode.IN)
                    .registerStoredProcedureParameter("barcode_prefix",        String.class,     ParameterMode.IN)
                    .registerStoredProcedureParameter("out_id",                Long.class,       ParameterMode.OUT)
                    .registerStoredProcedureParameter("out_code_full",         String.class,     ParameterMode.OUT)
                    .registerStoredProcedureParameter("out_barcode",           String.class,     ParameterMode.OUT);

            sp.setParameter("geo_code",        geoCode);
            sp.setParameter("analytic_code",   analyticCode);
            sp.setParameter("nature_code",     natureCode);
            sp.setParameter("libelle",         req.getLibelle());
            sp.setParameter("date_acquisition",
                    req.getDateAcquisition() != null ? Date.valueOf(req.getDateAcquisition()) : null);
            sp.setParameter("valeur",          req.getValeur() != null
                    ? BigDecimal.valueOf(req.getValeur()) : null);
            sp.setParameter("taux_amort",      req.getTauxAmortissement() != null
                    ? BigDecimal.valueOf(req.getTauxAmortissement()) : null);
            sp.setParameter("methode_amort",   methodeAmortissement);
            sp.setParameter("fournisseur_id",  req.getFournisseurId());
            sp.setParameter("description",     req.getDescription());
            sp.setParameter("location_id",     locationId);
            sp.setParameter("created_by",      userId);
            sp.setParameter("barcode_prefix",  barcodePrefix);

            sp.execute();

            // Récupération des valeurs OUTPUT
            Object outIdObj = sp.getOutputParameterValue("out_id");
            if (!(outIdObj instanceof Number outIdNumber)) {
                throw new BusinessException("La création de l'immobilisation n'a retourné aucun identifiant.");
            }
            Long   newId        = outIdNumber.longValue();
            String codeFull     = (String) sp.getOutputParameterValue("out_code_full");
            String barcodeValue = (String) sp.getOutputParameterValue("out_barcode");

            log.info("Immobilisation créée via sp_create_immobilisation: {} (id={}, barcode={}) par userId={}",
                    codeFull, newId, barcodeValue, userId);

            // Chargement de l'entité créée
            Immobilisation created = immobilisationRepository.findDetailedById(newId)
                    .orElseThrow(() -> new BusinessException(
                            "Immobilisation introuvable après création: id=" + newId));

            if ("UNITE_OEUVRE".equals(methodeAmortissement)) {
                created.setTotalUnitesOeuvre(req.getTotalUnitesOeuvre());
                created = immobilisationRepository.save(created);
            }

            return toDetailedResponse(created);

        } catch (DuplicateCodeException | BusinessException | ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            log.error("Erreur technique lors de l'exécution de sp_create_immobilisation", e);
            throw mapCreateStoredProcedureException(e);
        }
    }


    private boolean isPostgresDatabase() {
        return datasourceUrl != null && datasourceUrl.startsWith("jdbc:postgresql:");
    }

    /**
     * PostgreSQL equivalent of the SQL Server sp_create_immobilisation procedure.
     * A transaction-scoped advisory lock serializes sequence generation for the same
     * geographic/analytic/nature combination, even when no row exists yet.
     */
    private ImmobilisationResponse createImmobilisationPostgres(
            ImmobilisationCreateRequest req,
            Integer userId,
            String geoCode,
            Long locationId,
            String analyticCode,
            String natureCode,
            String methodeAmortissement,
            String barcodePrefix
    ) {
        if (geoCode == null || geoCode.isBlank() || geoCode.length() > 10) {
            throw new BusinessException("Le code géographique est obligatoire et doit faire entre 1 et 10 caractères.");
        }
        if (analyticCode == null || analyticCode.length() != 2) {
            throw new BusinessException("Le code analytique est obligatoire et doit faire exactement 2 caractères.");
        }
        if (natureCode == null || (natureCode.length() != 1 && natureCode.length() != 2)) {
            throw new BusinessException("Le code nature est obligatoire et doit faire 1 ou 2 caractères.");
        }
        if (req.getLibelle() == null || req.getLibelle().isBlank()) {
            throw new BusinessException("Le libellé est obligatoire.");
        }
        if (methodeAmortissement != null && methodeAmortissement.length() > 20) {
            throw new BusinessException("La méthode d'amortissement ne peut pas dépasser 20 caractères.");
        }
        if (req.getValeur() != null && req.getValeur() < 0) {
            throw new BusinessException("La valeur d'acquisition ne peut pas être négative.");
        }
        if (req.getTauxAmortissement() != null
                && (req.getTauxAmortissement() < 0 || req.getTauxAmortissement() > 100)) {
            throw new BusinessException("Le taux d'amortissement doit être compris entre 0 et 100.");
        }

        String lockKey = geoCode + "|" + analyticCode + "|" + natureCode;
        entityManager.createNativeQuery(
                        "SELECT pg_advisory_xact_lock(hashtextextended(CAST(:lockKey AS text), 0))"
                )
                .setParameter("lockKey", lockKey)
                .getSingleResult();

        Number maxSequence = (Number) entityManager.createNativeQuery(
                        "SELECT COALESCE(MAX(NULLIF(BTRIM(sequence_code), '')::INTEGER), 0) "
                                + "FROM immobilisations "
                                + "WHERE geo_code = :geoCode AND analytic_code = :analyticCode AND nature_code = :natureCode"
                )
                .setParameter("geoCode", geoCode)
                .setParameter("analyticCode", analyticCode)
                .setParameter("natureCode", natureCode)
                .getSingleResult();

        int sequence = maxSequence.intValue() + 1;
        if (sequence > 999) {
            throw new BusinessException("Limite de 999 séquences atteinte pour cette combinaison.");
        }

        String sequenceCode = String.format(Locale.ROOT, "%03d", sequence);
        String codeFull = geoCode + analyticCode + natureCode + sequenceCode;
        if (codeFull.length() > 17) {
            throw new BusinessException("Le code complet généré dépasse 17 caractères.");
        }
        if (immobilisationRepository.existsByCodeFull(codeFull)) {
            throw new DuplicateCodeException("Une immobilisation avec ce code existe déjà.");
        }

        String barcodeValue = barcodePrefix != null
                ? barcodePrefix + "-" + codeFull
                : "BC-" + codeFull;
        if (barcodeValue.length() > 50) {
            throw new BusinessException("Le code-barres généré dépasse 50 caractères.");
        }
        if (immobilisationRepository.existsByBarcodeValue(barcodeValue)) {
            throw new DuplicateCodeException("Une immobilisation avec ce code-barres existe déjà.");
        }

        com.antlantconsult.immobilisation_backend.entity.Fournisseur fournisseur = null;
        if (req.getFournisseurId() != null) {
            fournisseur = fournisseurRepository.findById(req.getFournisseurId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Fournisseur introuvable: " + req.getFournisseurId()));
        }

        Immobilisation immobilisation = Immobilisation.builder()
                .codeFull(codeFull)
                .geoCode(geoCode)
                .analyticCode(analyticCode)
                .natureCode(natureCode)
                .sequenceCode(sequenceCode)
                .barcodeValue(barcodeValue)
                .currentGeoCode(geoCode)
                .locationId(locationId)
                .libelle(req.getLibelle().trim())
                .etat("EN_SERVICE")
                .description(req.getDescription())
                .dateAcquisition(req.getDateAcquisition())
                .valeur(req.getValeur() != null ? BigDecimal.valueOf(req.getValeur()) : null)
                .tauxAmortissement(req.getTauxAmortissement() != null
                        ? BigDecimal.valueOf(req.getTauxAmortissement()) : null)
                .methodeAmortissement(methodeAmortissement)
                .totalUnitesOeuvre(req.getTotalUnitesOeuvre())
                .fournisseur(fournisseur)
                .createdBy(userId)
                .createdAt(LocalDateTime.now())
                .build();

        try {
            Immobilisation saved = immobilisationRepository.saveAndFlush(immobilisation);
            Immobilisation created = immobilisationRepository.findDetailedById(saved.getId())
                    .orElseThrow(() -> new BusinessException(
                            "Immobilisation introuvable après création: id=" + saved.getId()));
            log.info("Immobilisation créée via JPA/PostgreSQL: {} (id={}, barcode={}) par userId={}",
                    codeFull, created.getId(), barcodeValue, userId);
            return toDetailedResponse(created);
        } catch (DataIntegrityViolationException e) {
            String message = e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : "";
            if (message != null && (message.contains("code_full") || message.contains("barcode_value")
                    || message.contains("duplicate key"))) {
                throw new DuplicateCodeException("Une immobilisation avec ce code ou ce code-barres existe déjà.");
            }
            throw new BusinessException(
                    "Impossible d'enregistrer l'immobilisation : vérifiez les références et les données saisies.");
        }
    }

    // ─── READ ────────────────────────────────────────────────────────────────
    @Override
    @Transactional(readOnly = true)
    public ImmobilisationResponse getById(Long id) {
        Immobilisation i = immobilisationRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
        if (i.getDeletedAt() != null) throw new ResourceNotFoundException("Immobilisation supprimée");
        return toDetailedResponse(i);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImmobilisationListResponse> getAll() {
        Map<Long, AssetLocation> locationsById = buildLocationIndex();
        return immobilisationRepository.findAllByDeletedAtIsNull().stream()
                .map(asset -> toDetailedListResponse(asset, locationsById))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ImmobilisationListResponse> getPage(Pageable pageable) {
        Map<Long, AssetLocation> locationsById = buildLocationIndex();
        return immobilisationRepository.findPageByDeletedAtIsNull(pageable)
                .map(asset -> toDetailedListResponse(asset, locationsById));
    }

    @Override
    @Transactional(readOnly = true)
    public ImmobilisationResponse getByCodeFull(String codeFull) {
        return toDetailedResponse(
                immobilisationRepository.findByCodeFull(codeFull)
                        .orElseThrow(() -> new ResourceNotFoundException("Code introuvable: " + codeFull)));
    }

    @Override
    @Transactional(readOnly = true)
    public ImmobilisationResponse getByBarcode(String barcodeValue) {
        return toDetailedResponse(
                immobilisationRepository.findByBarcodeValue(barcodeValue)
                        .orElseThrow(() -> new ResourceNotFoundException("Code-barre introuvable: " + barcodeValue)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImmobilisationListResponse> getByGeoCode(String geoCode) {
        Map<Long, AssetLocation> locationsById = buildLocationIndex();
        return immobilisationRepository.findByGeoCode(normalize(geoCode)).stream()
                .map(asset -> toDetailedListResponse(asset, locationsById))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ImmobilisationListResponse> getPageByGeoCode(String geoCode, Pageable pageable) {
        Map<Long, AssetLocation> locationsById = buildLocationIndex();
        return immobilisationRepository.findPageByGeoCode(normalize(geoCode), pageable)
                .map(asset -> toDetailedListResponse(asset, locationsById));
    }

    // ─── DELETE via stored procedure ──────────────────────────────────────────
    @Override
    @Transactional
    public void deleteImmobilisation(Long id, Integer userId) {
        Immobilisation current = immobilisationRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
        if (current.getDeletedAt() != null)
            throw new BusinessException("Immobilisation déjà supprimée");

        dbSessionContextHelper.setUserId(userId);

        if (isPostgresDatabase()) {
            current.setDeletedAt(LocalDateTime.now());
            current.setDeletedBy(userId);
            immobilisationRepository.save(current);
            log.info("Immobilisation supprimée (soft delete) via JPA/PostgreSQL: id={} par userId={}", id, userId);
            return;
        }

        // SQL Server compatibility path used by the original local profile.
        entityManager.createStoredProcedureQuery("sp_delete_immobilisation")
                .registerStoredProcedureParameter("id",         Long.class,    ParameterMode.IN)
                .registerStoredProcedureParameter("deleted_by", Integer.class, ParameterMode.IN)
                .setParameter("id",         id)
                .setParameter("deleted_by", userId)
                .execute();

        log.info("Immobilisation supprimée (soft delete) via sp_delete_immobilisation: id={} par userId={}", id, userId);
    }

    @Override
    @Transactional
    public ImmobilisationResponse updateEtat(Long id, ImmobilisationEtatUpdateRequest request, Integer userId) {
        Immobilisation current = immobilisationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
        if (current.getDeletedAt() != null) {
            throw new BusinessException("Impossible de modifier l'état d'une immobilisation supprimée");
        }
        if ("CEDE".equals(current.getEtat())) {
            throw new BusinessException("L'état d'une immobilisation cédée ne peut plus être modifié");
        }

        String nouvelEtat = normalizeRequired(request.getEtat(), "L'état est requis")
                .toUpperCase(Locale.ROOT);
        if (!Set.of("EN_SERVICE", "DEGRADE", "HORS_SERVICE").contains(nouvelEtat)) {
            throw new BusinessException("État non autorisé. Les états modifiables sont EN_SERVICE, DEGRADE et HORS_SERVICE.");
        }
        current.setEtat(nouvelEtat);
        current.setUpdatedAt(LocalDateTime.now());
        current.setUpdatedBy(userId);
        immobilisationRepository.save(current);

        return immobilisationRepository.findDetailedById(id)
                .map(this::toDetailedResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
    }

    @Override
    @Transactional
    public ImmobilisationResponse updateImmobilisation(Long id, ImmobilisationCreateRequest req, Integer userId) {
        Immobilisation current = immobilisationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
        if (current.getDeletedAt() != null) {
            throw new BusinessException("Impossible de modifier une immobilisation supprimée");
        }
        if ("CEDE".equals(current.getEtat())) {
            throw new BusinessException("Impossible de modifier une immobilisation cédée");
        }

        String methodeAmortissement = validateAmortizationRequest(req);
        if (!normalizeRequired(req.getGeoCode(), "Le code géographique est requis")
                .equalsIgnoreCase(current.getGeoCode())
                || !normalizeRequired(req.getAnalyticCode(), "Le code analytique est requis")
                .equalsIgnoreCase(current.getAnalyticCode())
                || !normalizeRequired(req.getNatureCode(), "Le code nature est requis")
                .equalsIgnoreCase(current.getNatureCode())) {
            throw new BusinessException(
                    "Les codes de codification sont immuables après création; utilisez une procédure de recodification dédiée.");
        }

        BigDecimal nouvelleValeur = BigDecimal.valueOf(req.getValeur());
        BigDecimal nouveauTaux = req.getTauxAmortissement() != null
                ? BigDecimal.valueOf(req.getTauxAmortissement()) : null;
        boolean parametresFinanciersModifies =
                !Objects.equals(current.getDateAcquisition(), req.getDateAcquisition())
                || !sameDecimal(current.getValeur(), nouvelleValeur)
                || !sameDecimal(current.getTauxAmortissement(), nouveauTaux)
                || !Objects.equals(current.getMethodeAmortissement(), methodeAmortissement)
                || !Objects.equals(current.getTotalUnitesOeuvre(), req.getTotalUnitesOeuvre());
        if (parametresFinanciersModifies && planAmortissementRepository.existsByImmobilisationId(id)) {
            throw new BusinessException(
                    "Un plan d'amortissement existe déjà; toute modification financière doit passer par une opération comptable contrôlée.");
        }

        current.setLibelle(req.getLibelle());
        current.setDescription(req.getDescription());
        current.setDateAcquisition(req.getDateAcquisition());
        current.setValeur(nouvelleValeur);
        current.setTauxAmortissement(nouveauTaux);
        current.setMethodeAmortissement(methodeAmortissement);
        current.setTotalUnitesOeuvre(req.getTotalUnitesOeuvre());

        if (req.getFournisseurId() != null) {
            current.setFournisseur(fournisseurRepository.findById(req.getFournisseurId())
                    .orElseThrow(() -> new ResourceNotFoundException("Fournisseur introuvable: " + req.getFournisseurId())));
        } else {
            current.setFournisseur(null);
        }

        if (req.getLocationId() != null && Boolean.TRUE.equals(req.getClearLocation())) {
            throw new BusinessException("Choisissez une localisation ou demandez explicitement son retrait, pas les deux.");
        }
        if (req.getLocationId() != null) {
            AssetLocation room = assetLocationRepository.findActiveById(req.getLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Localisation introuvable: " + req.getLocationId()));
            if (!"ROOM".equals(room.getLocationType())) {
                throw new BusinessException("La localisation sélectionnée doit être de type ROOM");
            }
            current.setLocationId(room.getId());
            current.setCurrentGeoCode(room.getGeoCode());
        } else if (Boolean.TRUE.equals(req.getClearLocation())) {
            current.setLocationId(null);
        }

        current.setUpdatedAt(LocalDateTime.now());
        current.setUpdatedBy(userId);
        immobilisationRepository.save(current);

        log.info("Immobilisation modifiée: {} (id={}) par userId={}", current.getCodeFull(), id, userId);

        return getById(id);
    }

    // ─── TRANSFERT ────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public ImmobilisationResponse transferer(Long id, String geoDestination, Integer userId) {
        Immobilisation immo = immobilisationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
        if (immo.getDeletedAt() != null)
            throw new BusinessException("Impossible de transférer une immobilisation supprimée");
        if ("CEDE".equals(immo.getEtat()))
            throw new BusinessException("Impossible de transférer une immobilisation cédée");

        String geoDest = normalize(geoDestination);
        geoRefRepository.findByGeoCode(geoDest)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel géographique non trouvé: " + geoDest));

        String geoOrigin = immo.getCurrentGeoCode();
        dbSessionContextHelper.setUserId(userId);

        immo.setCurrentGeoCode(geoDest);
        immo.setLocationId(null);
        immo.setUpdatedAt(LocalDateTime.now());
        immo.setUpdatedBy(userId);
        immobilisationRepository.save(immo);

        mouvementService.createMouvement(MouvementCreateRequest.builder()
                .immobilisationId(immo.getId())
                .typeMouvement("TRANSFERT")
                .origineGeo(geoOrigin)
                .destinationGeo(geoDest)
                .commentaire("Transfert d'immobilisation")
                .build(), userId);

        log.info("Transfert: {} de {} → {} par userId={}", immo.getCodeFull(), geoOrigin, geoDest, userId);
        return immobilisationRepository.findDetailedById(id)
                .map(this::toDetailedResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + id));
    }

    // ─── SCAN ────────────────────────────────────────────────────────────────
    @Override
    @Transactional
    public ImmobilisationResponse scanner(String barcodeValue, String geoCode, Integer userId) {
        Immobilisation found = immobilisationRepository.findByBarcodeValue(barcodeValue)
                .orElseThrow(() -> new ResourceNotFoundException("Code-barre introuvable: " + barcodeValue));
        Immobilisation immo = immobilisationRepository.findByIdForUpdate(found.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + found.getId()));
        if (immo.getDeletedAt() != null)
            throw new BusinessException("Impossible de scanner une immobilisation supprimée");
        if ("CEDE".equals(immo.getEtat()))
            throw new BusinessException("Impossible de scanner une immobilisation cédée");

        String normalizedGeo = normalize(geoCode);
        geoRefRepository.findByGeoCode(normalizedGeo)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel géographique non trouvé: " + normalizedGeo));

        String geoOrigin = immo.getCurrentGeoCode();
        dbSessionContextHelper.setUserId(userId);

        immo.setCurrentGeoCode(normalizedGeo);
        immo.setLocationId(null);
        immo.setUpdatedAt(LocalDateTime.now());
        immo.setUpdatedBy(userId);
        immobilisationRepository.save(immo);

        mouvementService.createMouvement(MouvementCreateRequest.builder()
                .immobilisationId(immo.getId())
                .typeMouvement("SCAN")
                .origineGeo(geoOrigin)
                .destinationGeo(normalizedGeo)
                .commentaire("Scan d'immobilisation")
                .build(), userId);

        log.info("Scan: {} de {} → {} par userId={}", immo.getCodeFull(), geoOrigin, normalizedGeo, userId);
        return immobilisationRepository.findDetailedById(immo.getId())
                .map(this::toDetailedResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + immo.getId()));
    }

    // ─── PDF Export ────────────────────────────────────────────────────────────
    @Override
    @Transactional(readOnly = true)
    public void writeImmobilisationsReportPdf(OutputStream outputStream) throws IOException {
        long totalActifs = immobilisationRepository.countByDeletedAtIsNull();
        BigDecimal totalValeur = immobilisationRepository.sumActiveValues();
        Pageable pageable = PageRequest.of(0, 500);
        Page<Immobilisation> assetsPage = immobilisationRepository.findPageByDeletedAtIsNull(pageable);

        PdfWriter writer = new PdfWriter(outputStream);
        PdfDocument pdfDoc = new PdfDocument(writer);
        Document document = new Document(pdfDoc);

        PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        PdfFont regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

        // ─── Titre ───────────────────────────────────────────────────────────
        Paragraph title = new Paragraph("BILAN DES IMMOBILISATIONS")
                .setFont(boldFont).setFontSize(16).setTextAlignment(TextAlignment.CENTER);
        document.add(title);

        Paragraph subtitle = new Paragraph("État complet du patrimoine immobilisé")
                .setFont(regularFont).setFontSize(11).setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(8).setMarginBottom(8);
        document.add(subtitle);

        // ─── Informations générales ──────────────────────────────────────────
        Paragraph stats = new Paragraph()
                .setFont(regularFont).setFontSize(10)
                .setMarginBottom(16);
        stats.add("Total actifs : " + totalActifs + " | ")
             .add("Valeur totale : " + String.format("%.2f XOF", totalValeur));
        document.add(stats);

        Paragraph generated = new Paragraph("Généré le " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                .setFont(regularFont).setFontSize(9).setTextAlignment(TextAlignment.RIGHT)
                .setMarginBottom(16);
        document.add(generated);

        // ─── Tableau ──────────────────────────────────────────────────────────
        Table table = new Table(UnitValue.createPercentArray(8)).useAllAvailableWidth();

        // Entêtes
        String[] headers = {"Code", "Libellé", "Nature", "Localisation", "Valeur Brute", "Taux", "Méthode", "État"};
        for (String header : headers) {
            Cell cell = new Cell().add(new Paragraph(header)
                    .setFont(boldFont).setFontSize(9))
                    .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                    .setTextAlignment(TextAlignment.CENTER);
            table.addCell(cell);
        }

        // Données
        while (true) {
            for (Immobilisation immo : assetsPage.getContent()) {
                table.addCell(createCell(immo.getCodeFull(), TextAlignment.LEFT, 8));
                table.addCell(createCell(immo.getLibelle(), TextAlignment.LEFT, 8));
                table.addCell(createCell(immo.getNatureRef() != null ? immo.getNatureRef().getLibelle() : immo.getNatureCode(), TextAlignment.CENTER, 8));
                table.addCell(createCell(immo.getCurrentGeoCode() != null ? immo.getCurrentGeoCode() : "N/A", TextAlignment.CENTER, 8));
                table.addCell(createCell(formatMoney(immo.getValeur()), TextAlignment.RIGHT, 8));
                table.addCell(createCell(immo.getTauxAmortissement() != null ? immo.getTauxAmortissement() + "%" : "N/A", TextAlignment.CENTER, 8));
                table.addCell(createCell(immo.getMethodeAmortissement() != null ? immo.getMethodeAmortissement() : "N/A", TextAlignment.CENTER, 8));

                Cell etatCell = createCell(immo.getEtat() != null ? immo.getEtat() : "N/A", TextAlignment.CENTER, 8);
                if ("CEDE".equals(immo.getEtat())) {
                    etatCell.setBackgroundColor(com.itextpdf.kernel.colors.ColorConstants.LIGHT_GRAY);
                }
                table.addCell(etatCell);
            }
            if (!assetsPage.hasNext()) {
                break;
            }
            assetsPage = immobilisationRepository.findPageByDeletedAtIsNull(assetsPage.nextPageable());
        }

        document.add(table);
        document.close();
    }

    private Cell createCell(String content, TextAlignment alignment, int fontSize) {
        return new Cell().add(new Paragraph(content).setFontSize(fontSize).setTextAlignment(alignment))
                .setTextAlignment(alignment);
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format("%.2f", amount);
    }

    private ImmobilisationResponse toDetailedResponse(Immobilisation immobilisation) {
        return enrichResponse(immobilisationMapper.toResponse(immobilisation), immobilisation, buildLocationIndex());
    }

    private ImmobilisationListResponse toDetailedListResponse(
            Immobilisation immobilisation,
            Map<Long, AssetLocation> locationsById
    ) {
        return enrichListResponse(immobilisationMapper.toListResponse(immobilisation), immobilisation, locationsById);
    }

    private ImmobilisationResponse enrichResponse(
            ImmobilisationResponse response,
            Immobilisation immobilisation,
            Map<Long, AssetLocation> locationsById
    ) {
        AssetLocation location = immobilisation.getLocationId() != null ? locationsById.get(immobilisation.getLocationId()) : null;
        if (location != null) {
            response.setLocationId(location.getId());
            response.setLocationCode(location.getCode());
            response.setLocationLabel(location.getLabel());
            response.setLocationType(location.getLocationType());
            response.setLocationPath(buildLocationPath(location, locationsById));
        }
        return response;
    }

    private ImmobilisationListResponse enrichListResponse(
            ImmobilisationListResponse response,
            Immobilisation immobilisation,
            Map<Long, AssetLocation> locationsById
    ) {
        AssetLocation location = immobilisation.getLocationId() != null ? locationsById.get(immobilisation.getLocationId()) : null;
        if (location != null) {
            response.setLocationId(location.getId());
            response.setLocationCode(location.getCode());
            response.setLocationLabel(location.getLabel());
            response.setLocationType(location.getLocationType());
            response.setLocationPath(buildLocationPath(location, locationsById));
        }
        return response;
    }

    private Map<Long, AssetLocation> buildLocationIndex() {
        return assetLocationRepository.findAllActive().stream()
                .collect(Collectors.toMap(AssetLocation::getId, Function.identity(), (left, right) -> left, LinkedHashMap::new));
    }

    private String buildLocationPath(AssetLocation location, Map<Long, AssetLocation> locationsById) {
        List<String> labels = new ArrayList<>();
        AssetLocation current = location;
        Set<Long> guard = new HashSet<>();
        while (current != null && current.getId() != null && guard.add(current.getId())) {
            labels.add(current.getLabel());
            current = current.getParentId() != null ? locationsById.get(current.getParentId()) : null;
        }
        Collections.reverse(labels);
        return String.join(" / ", labels);
    }

    private ResolvedCreationLocation resolveCreationLocation(ImmobilisationCreateRequest request) {
        if (request.getLocationId() != null) {
            AssetLocation room = assetLocationRepository.findActiveById(request.getLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Localisation introuvable: " + request.getLocationId()));
            if (!"ROOM".equals(room.getLocationType())) {
                throw new BusinessException("La localisation sélectionnée doit être de type ROOM");
            }
            return new ResolvedCreationLocation(room.getGeoCode(), room.getId());
        }
        return new ResolvedCreationLocation(
                normalizeRequired(request.getGeoCode(), "Le code géographique ou le locationId sont requis"),
                null
        );
    }

    // ─── Utilitaire ───────────────────────────────────────────────────────────
    private String normalizeRequired(String raw, String message) {
        String normalized = normalize(raw);
        if (normalized == null) {
            throw new BusinessException(message);
        }
        return normalized;
    }

    private String validateAmortizationRequest(ImmobilisationCreateRequest request) {
        String methode = normalizeRequired(request.getMethodeAmortissement(),
                "La méthode d'amortissement est requise").toUpperCase(Locale.ROOT);
        if (!Set.of("LINEAIRE", "DEGRESSIF", "UNITE_OEUVRE").contains(methode)) {
            throw new BusinessException("Méthode d'amortissement non supportée: " + methode);
        }
        if ("UNITE_OEUVRE".equals(methode)) {
            if (request.getTotalUnitesOeuvre() == null || request.getTotalUnitesOeuvre() <= 0) {
                throw new BusinessException("Le total d'unités d'œuvre doit être positif pour cette méthode.");
            }
        } else if (request.getTauxAmortissement() == null
                || request.getTauxAmortissement() <= 0
                || request.getTauxAmortissement() > 100
                || request.getTotalUnitesOeuvre() != null) {
            throw new BusinessException(
                    "Les méthodes LINEAIRE et DEGRESSIF exigent un taux positif et n'acceptent pas d'unités d'œuvre.");
        }
        return methode;
    }

    private boolean sameDecimal(BigDecimal first, BigDecimal second) {
        return first == null ? second == null : second != null && first.compareTo(second) == 0;
    }

    private String normalize(String raw) {
        return raw == null ? null : raw.trim().toUpperCase();
    }

    private String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private RuntimeException mapCreateStoredProcedureException(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof SQLException sqlEx) {
                int errorCode = sqlEx.getErrorCode();
                if (errorCode == 2627 || errorCode == 2601) {
                    return new DuplicateCodeException("Une immobilisation avec ce code ou ce code-barres existe déjà.");
                }
                if (errorCode == 547) {
                    return new BusinessException("Référence ou localisation invalide pour la création de l'immobilisation.");
                }
            }
            String msg = cursor.getMessage();
            if (msg != null) {
                if (msg.contains("Limite de 999")) {
                    return new BusinessException("Limite de 999 séquences atteinte pour cette combinaison.");
                }
                if (msg.contains("existe déjà") || msg.contains("UNIQUE KEY") || msg.contains("duplicate key")) {
                    return new DuplicateCodeException("Une immobilisation avec ce code ou ce code-barres existe déjà.");
                }
                if (msg.contains("Localisation introuvable") || msg.contains("type ROOM")) {
                    return new BusinessException("La localisation sélectionnée est invalide ou n'est pas de type ROOM.");
                }
            }
            cursor = cursor.getCause();
        }
        return new IllegalStateException("Erreur technique lors de la création de l'immobilisation.");
    }

    private record ResolvedCreationLocation(String geoCode, Long locationId) {
    }
}
