package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.CessionCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.CessionResponse;
import com.antlantconsult.immobilisation_backend.entity.Cession;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.CessionRepository;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CessionServiceImpl {

    private final CessionRepository        cessionRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final PlanAmortissementRepository planAmortissementRepository;
    private final AmortissementRepository amortissementRepository;

    @Transactional
    public CessionResponse creerCession(CessionCreateRequest req, Integer userId) {
        Immobilisation immo = immobilisationRepository.findByIdForUpdate(req.getImmobilisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + req.getImmobilisationId()));

        if (immo.getDeletedAt() != null)
            throw new BusinessException("Immobilisation déjà supprimée");
        if ("CEDE".equals(immo.getEtat()))
            throw new BusinessException("Cette immobilisation a déjà été cédée");
        if (cessionRepository.existsByImmobilisationId(immo.getId()))
            throw new BusinessException("Cession déjà enregistrée pour cette immobilisation");
        if (amortissementRepository.existsByImmobilisationId(immo.getId())) {
            throw new BusinessException(
                    "Des amortissements manuels existent; réconciliez-les avec le plan avant la cession.");
        }

        if (immo.getDateAcquisition() != null && req.getDateCession().isBefore(immo.getDateAcquisition())) {
            throw new BusinessException("La date de cession ne peut pas précéder la date d'acquisition");
        }

        BigDecimal vnc = planAmortissementRepository
                .findTopByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeDesc(
                        immo.getId(), req.getDateCession().getYear())
                .map(plan -> plan.getVnc() != null ? plan.getVnc() : BigDecimal.ZERO)
                .orElseGet(() -> {
                    if (immo.getTauxAmortissement() != null
                            && immo.getTauxAmortissement().compareTo(BigDecimal.ZERO) > 0
                            && !"UNITE_OEUVRE".equalsIgnoreCase(immo.getMethodeAmortissement())) {
                        throw new BusinessException(
                                "Générez le plan d'amortissement avant d'enregistrer la cession.");
                    }
                    return immo.getValeur() != null ? immo.getValeur() : BigDecimal.ZERO;
                });
        if (vnc.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("La VNC calculée ne peut pas être négative; vérifiez le plan d'amortissement.");
        }
        BigDecimal prix = req.getPrixCession() != null ? req.getPrixCession() : BigDecimal.ZERO;
        BigDecimal gainPerte = prix.subtract(vnc);

        Cession cession = Cession.builder()
                .immobilisation(immo)
                .dateCession(req.getDateCession())
                .typeSortie(req.getTypeSortie())
                .prixCession(prix)
                .vncCession(vnc)
                .gainPerte(gainPerte)
                .motif(req.getMotif())
                .documentRef(req.getDocumentRef())
                .createdBy(userId)
                .createdAt(LocalDateTime.now())
                .build();

        Cession saved = cessionRepository.save(cession);

        // Marquer l'immobilisation comme cédée (soft-update statut)
        immo.setEtat("CEDE");
        immo.setUpdatedAt(LocalDateTime.now());
        immo.setUpdatedBy(userId);
        immobilisationRepository.save(immo);

        log.info("Cession créée: immo {} (type={}, gain/perte={})", immo.getCodeFull(), req.getTypeSortie(), gainPerte);
        return toResponse(saved);
    }

    public List<CessionResponse> getAll() {
        return cessionRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<CessionResponse> getPage(Pageable pageable) {
        return cessionRepository.findAllByOrderByCreatedAtDescIdDesc(pageable).map(this::toResponse);
    }

    public CessionResponse getById(Long id) {
        return toResponse(cessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cession non trouvée: " + id)));
    }

    private CessionResponse toResponse(Cession c) {
        Immobilisation immo = c.getImmobilisation();
        return CessionResponse.builder()
                .id(c.getId())
                .immobilisationId(immo != null ? immo.getId() : null)
                .immobilisationLibelle(immo != null ? immo.getLibelle() : null)
                .immobilisationCode(immo != null ? immo.getCodeFull() : null)
                .dateCession(c.getDateCession())
                .typeSortie(c.getTypeSortie())
                .prixCession(c.getPrixCession())
                .vncCession(c.getVncCession())
                .gainPerte(c.getGainPerte())
                .motif(c.getMotif())
                .documentRef(c.getDocumentRef())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
