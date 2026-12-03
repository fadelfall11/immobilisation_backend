package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.entity.*;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.*;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventaireServiceImpl {

    private final SessionInventaireRepository sessionRepo;
    private final InventaireLigneRepository   ligneRepo;
    private final ImmobilisationRepository    immobilisationRepo;
    private final AssetLocationRepository     assetLocationRepository;

    /** Créer une nouvelle session d'inventaire et initialiser les lignes */
    @Transactional
    public SessionInventaireResponse creerSession(SessionInventaireCreateRequest req, Integer userId) {
        java.util.Set<Long> descendants = null;
        if (req.getLocationId() != null) {
            assetLocationRepository.findActiveById(req.getLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Localisation d'inventaire introuvable: " + req.getLocationId()));
            List<AssetLocation> allLocations = assetLocationRepository.findAllActive();
            descendants = collectDescendantIds(req.getLocationId(), allLocations);
        }

        SessionInventaire session = SessionInventaire.builder()
                .libelle(req.getLibelle())
                .dateDebut(req.getDateDebut() != null ? req.getDateDebut() : LocalDate.now())
                .statut("EN_COURS")
                .totalActifs(0)
                .actifsScannes(0)
                .tauxInventaire(0.0)
                .responsableId(userId)
                .createdBy(userId)
                .createdAt(LocalDateTime.now())
                .build();
        session = sessionRepo.save(session);

        int total = descendants == null
                ? ligneRepo.initializeAllAssets(session.getId())
                : ligneRepo.initializeAssetsAtLocations(session.getId(), new java.util.ArrayList<>(descendants));
        session.setTotalActifs(total);
        session = sessionRepo.save(session);

        log.info("Session inventaire créée: {} actifs enregistrés", total);
        return toSessionResponse(session);
    }

    private java.util.Set<Long> collectDescendantIds(Long rootId, List<AssetLocation> allLocations) {
        Map<Long, List<AssetLocation>> childrenByParent = allLocations.stream()
                .filter(location -> location.getParentId() != null)
                .collect(Collectors.groupingBy(AssetLocation::getParentId));
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        java.util.Deque<Long> stack = new java.util.ArrayDeque<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (!ids.add(current)) {
                continue;
            }
            for (AssetLocation child : childrenByParent.getOrDefault(current, List.of())) {
                stack.push(child.getId());
            }
        }
        return ids;
    }

    public List<SessionInventaireResponse> getAllSessions() {
        return sessionRepo.findAllByOrderByCreatedAtDesc()
                .stream().map(this::toSessionResponse).collect(Collectors.toList());
    }

    public Page<SessionInventaireResponse> getSessionsPage(Pageable pageable) {
        return sessionRepo.findAllByOrderByCreatedAtDescIdDesc(pageable).map(this::toSessionResponse);
    }

    public List<InventaireLigneResponse> getLignes(Long sessionId) {
        return ligneRepo.findBySessionId(sessionId)
                .stream().map(this::toLigneResponse).collect(Collectors.toList());
    }

    /** Scanner un actif par code-barre ou code complet */
    @Transactional
    public InventaireLigneResponse scannerActif(ScanInventaireRequest req, Integer userId) {
        SessionInventaire session = sessionRepo.findByIdForUpdate(req.getSessionId())
                .orElseThrow(() -> new ResourceNotFoundException("Session non trouvée: " + req.getSessionId()));
        if (!"EN_COURS".equals(session.getStatut())) {
            throw new BusinessException("Impossible de scanner un actif dans une session qui n'est pas ouverte.");
        }

        // Trouver l'immobilisation par code-barre ou codeFull
        Immobilisation found = immobilisationRepo.findByBarcodeValue(req.getQrCodeScanne())
                .or(() -> immobilisationRepo.findByCodeFull(req.getQrCodeScanne()))
                .orElseThrow(() -> new ResourceNotFoundException("Actif non trouvé pour le code: " + req.getQrCodeScanne()));
        Immobilisation immo = immobilisationRepo.findByIdForUpdate(found.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Actif non trouvé: " + found.getId()));
        if ("CEDE".equals(immo.getEtat())) {
            throw new BusinessException("Une immobilisation cédée ne peut pas être scannée dans un inventaire actif.");
        }

        InventaireLigne ligne = ligneRepo.findBySessionIdAndImmobilisationId(session.getId(), immo.getId())
                .orElseThrow(() -> new BusinessException("Actif non inclus dans cette session d'inventaire"));

        ligne.setPresent(true);
        ligne.setQrCodeScanne(req.getQrCodeScanne());
        ligne.setRemarques(req.getRemarques());
        ligne.setDateScan(LocalDateTime.now());
        ligne.setScannePar(userId);
        ligne.setEcartConstate(false);
        InventaireLigne saved = ligneRepo.save(ligne);

        // Mettre à jour les stats de la session
        InventaireLigneRepository.SessionScanStats stats = ligneRepo.getSessionScanStats(session.getId());
        if (stats == null) {
            throw new IllegalStateException("Impossible de recalculer les statistiques de l'inventaire.");
        }
        long scannes = stats.getScanned();
        long total = stats.getTotal();
        session.setActifsScannes(Math.toIntExact(scannes));
        session.setTauxInventaire(total > 0 ? (scannes * 100.0 / total) : 0.0);
        sessionRepo.save(session);

        return toLigneResponse(saved);
    }

    /** Clôturer une session et marquer les actifs non scannés comme écarts */
    @Transactional
    public SessionInventaireResponse cloturerSession(Long sessionId) {
        SessionInventaire session = sessionRepo.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session non trouvée: " + sessionId));
        if (!"EN_COURS".equals(session.getStatut()))
            throw new BusinessException("Session déjà clôturée");

        ligneRepo.markMissingAssetsAsDiscrepancies(sessionId);

        session.setStatut("CLOTURE");
        session.setDateFin(LocalDate.now());
        return toSessionResponse(sessionRepo.save(session));
    }

    private SessionInventaireResponse toSessionResponse(SessionInventaire s) {
        return SessionInventaireResponse.builder()
                .id(s.getId()).libelle(s.getLibelle())
                .dateDebut(s.getDateDebut()).dateFin(s.getDateFin())
                .statut(s.getStatut()).tauxInventaire(s.getTauxInventaire())
                .totalActifs(s.getTotalActifs()).actifsScannes(s.getActifsScannes())
                .createdAt(s.getCreatedAt()).build();
    }

    private InventaireLigneResponse toLigneResponse(InventaireLigne l) {
        Immobilisation immo = l.getImmobilisation();
        return InventaireLigneResponse.builder()
                .id(l.getId()).sessionId(l.getSession() != null ? l.getSession().getId() : null)
                .immobilisationId(immo != null ? immo.getId() : null)
                .immobilisationLibelle(immo != null ? immo.getLibelle() : null)
                .immobilisationCode(immo != null ? immo.getCodeFull() : null)
                .currentGeoCode(immo != null ? immo.getCurrentGeoCode() : null)
                .present(l.getPresent()).qrCodeScanne(l.getQrCodeScanne())
                .ecartConstate(l.getEcartConstate()).remarques(l.getRemarques())
                .dateScan(l.getDateScan()).build();
    }

    public byte[] generateInventoryReportPdf(Long sessionId) throws IOException {
        SessionInventaire session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session non trouvée: " + sessionId));

        List<InventaireLigne> lignes = ligneRepo.findBySessionId(sessionId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdfDoc = new PdfDocument(writer);
        Document document = new Document(pdfDoc);

        PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        PdfFont regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

        // ─── Titre ───────────────────────────────────────────────────────────
        Paragraph title = new Paragraph("RAPPORT D'INVENTAIRE")
                .setFont(boldFont).setFontSize(16).setTextAlignment(TextAlignment.CENTER);
        document.add(title);

        Paragraph subtitle = new Paragraph("Session : " + session.getLibelle())
                .setFont(regularFont).setFontSize(11).setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(8).setMarginBottom(8);
        document.add(subtitle);

        // ─── Informations générales ──────────────────────────────────────────
        Paragraph info = new Paragraph()
                .setFont(regularFont).setFontSize(10);
        info.add("Date début : " + session.getDateDebut() + " | ")
            .add("Date fin : " + (session.getDateFin() != null ? session.getDateFin() : "N/A") + " | ")
            .add("Statut : " + session.getStatut());
        document.add(info);

        Paragraph stats = new Paragraph()
                .setFont(regularFont).setFontSize(10)
                .setMarginTop(8).setMarginBottom(16);
        stats.add("Total actifs : " + session.getTotalActifs() + " | ")
             .add("Actifs scannés : " + session.getActifsScannes() + " | ")
             .add("Taux d'inventaire : " + String.format("%.2f%%", session.getTauxInventaire()) + " | ")
             .add("Écarts constatés : " + lignes.stream().filter(l -> Boolean.TRUE.equals(l.getEcartConstate())).count());
        document.add(stats);

        Paragraph generated = new Paragraph("Généré le " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                .setFont(regularFont).setFontSize(9).setTextAlignment(TextAlignment.RIGHT)
                .setMarginBottom(16);
        document.add(generated);

        // ─── Tableau ──────────────────────────────────────────────────────────
        Table table = new Table(UnitValue.createPercentArray(6)).useAllAvailableWidth();

        // Entêtes
        String[] headers = {"Code", "Libellé", "Localisation", "Scanné", "Écart", "Remarques"};
        for (String header : headers) {
            Cell cell = new Cell().add(new Paragraph(header)
                    .setFont(boldFont).setFontSize(9))
                    .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                    .setTextAlignment(TextAlignment.CENTER);
            table.addCell(cell);
        }

        // Données
        for (InventaireLigne ligne : lignes) {
            Immobilisation immo = ligne.getImmobilisation();
            table.addCell(createCell(immo.getCodeFull(), TextAlignment.LEFT, 9));
            table.addCell(createCell(immo.getLibelle(), TextAlignment.LEFT, 9));
            table.addCell(createCell(immo.getCurrentGeoCode() != null ? immo.getCurrentGeoCode() : "N/A", TextAlignment.CENTER, 9));
            table.addCell(createCell(ligne.getPresent() ? "OUI" : "NON", TextAlignment.CENTER, 9));
            Cell ecartCell = createCell(ligne.getEcartConstate() ? "OUI" : "NON", TextAlignment.CENTER, 9);
            if (ligne.getEcartConstate()) {
                ecartCell.setBackgroundColor(com.itextpdf.kernel.colors.ColorConstants.YELLOW);
            }
            table.addCell(ecartCell);
            table.addCell(createCell(ligne.getRemarques() != null ? ligne.getRemarques() : "", TextAlignment.LEFT, 9));
        }

        document.add(table);
        document.close();

        return baos.toByteArray();
    }

    private Cell createCell(String content, TextAlignment alignment, int fontSize) {
        return new Cell().add(new Paragraph(content).setFontSize(fontSize).setTextAlignment(alignment))
                .setTextAlignment(alignment);
    }
}
