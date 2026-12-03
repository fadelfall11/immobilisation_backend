package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.PlanAmortissementResponse;
import com.antlantconsult.immobilisation_backend.dto.UnitesOeuvreRequest;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.PlanAmortissement;
import com.antlantconsult.immobilisation_backend.entity.Reevaluation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ReevaluationRepository;
import com.itextpdf.io.font.constants.StandardFonts;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanAmortissementServiceImpl {

    private final PlanAmortissementRepository planRepo;
    private final ImmobilisationRepository    immobilisationRepo;
    private final AmortissementCalculService  calculService;
    private final ReevaluationRepository reevaluationRepository;
    private final AmortissementRepository amortissementRepository;

    public List<PlanAmortissementResponse> getPlan(Long immobilisationId) {
        return planRepo.findByImmobilisationIdOrderByAnneeAsc(immobilisationId)
                .stream()
                .map(p -> PlanAmortissementResponse.builder()
                        .id(p.getId())
                        .immobilisationId(immobilisationId)
                        .annee(p.getAnnee())
                        .dotation(p.getDotation())
                        .amortCumule(p.getAmortCumule())
                        .vnc(p.getVnc())
                        .methode(p.getMethode())
                        .unitesOeuvre(p.getUnitesOeuvre())
                        .createdAt(p.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public List<PlanAmortissementResponse> recalculer(Long immobilisationId) {
        Immobilisation immo = immobilisationRepo.findByIdForUpdate(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + immobilisationId));
        if (planRepo.existsByImmobilisationId(immobilisationId)) {
            calculService.recalculerProspectivement(immo, LocalDate.now());
        } else {
            calculService.genererPlan(immo);
        }
        return getPlan(immobilisationId);
    }

    @Transactional
    public List<PlanAmortissementResponse> enregistrerUnitesOeuvre(
            Long immobilisationId,
            UnitesOeuvreRequest request) {
        Immobilisation immo = immobilisationRepo.findByIdForUpdate(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + immobilisationId));
        if (immo.getDeletedAt() != null || "CEDE".equals(immo.getEtat())) {
            throw new BusinessException("Une immobilisation supprimée ou cédée ne peut pas recevoir d'unités d'œuvre.");
        }
        if (amortissementRepository.existsByImmobilisationId(immobilisationId)) {
            throw new BusinessException(
                    "Des amortissements manuels existent; réconciliez-les avant d'utiliser le plan automatique.");
        }
        if (!"UNITE_OEUVRE".equalsIgnoreCase(immo.getMethodeAmortissement())) {
            throw new BusinessException("Cette immobilisation n'utilise pas la méthode UNITE_OEUVRE.");
        }
        Long totalUnites = immo.getTotalUnitesOeuvre();
        if (totalUnites == null || totalUnites <= 0) {
            throw new BusinessException("Le volume total d'unités d'œuvre n'est pas renseigné.");
        }

        int annee = request.getAnnee();
        int anneeAcquisition = immo.getDateAcquisition() != null
                ? immo.getDateAcquisition().getYear() : annee;
        if (annee < anneeAcquisition || annee > LocalDate.now().getYear()) {
            throw new BusinessException("L'année saisie doit être comprise entre l'acquisition et l'année en cours.");
        }

        List<PlanAmortissement> lignes = planRepo.findByImmobilisationIdOrderByAnneeAsc(immobilisationId);
        PlanAmortissement ligneAnnee = lignes.stream()
                .filter(ligne -> ligne.getAnnee() == annee)
                .findFirst()
                .orElse(null);
        if (ligneAnnee != null && annee < LocalDate.now().getYear()) {
            if (java.util.Objects.equals(ligneAnnee.getUnitesOeuvre(), request.getUnitesRealisees())) {
                return getPlan(immobilisationId);
            }
            throw new BusinessException("Les unités d'un exercice antérieur ne peuvent pas être modifiées.");
        }
        if (ligneAnnee == null) {
            int prochaineAnnee = lignes.isEmpty()
                    ? anneeAcquisition
                    : lignes.get(lignes.size() - 1).getAnnee() + 1;
            if (annee != prochaineAnnee) {
                throw new BusinessException("Saisissez les unités d'œuvre dans l'ordre des exercices, sans en omettre.");
            }
        }

        Reevaluation reevaluation = reevaluationRepository
                .findFirstByImmobilisationIdOrderByDateReevaluationDesc(immobilisationId)
                .orElse(null);
        if (reevaluation != null && reevaluation.getDateReevaluation() != null
                && annee <= reevaluation.getDateReevaluation().getYear()
                && (ligneAnnee == null || !java.util.Objects.equals(
                        ligneAnnee.getUnitesOeuvre(), request.getUnitesRealisees()))) {
            throw new BusinessException(
                    "Après une réévaluation, les unités de l'exercice d'effet sont figées; les nouvelles dotations commencent l'exercice suivant.");
        }

        List<PlanAmortissement> precedentes = lignes.stream()
                .filter(ligne -> ligne.getAnnee() < annee)
                .toList();
        long unitesConsommees = sumUnits(precedentes);
        long unitesCourantes = request.getUnitesRealisees();
        long unitesRestantes = totalUnites - unitesConsommees;
        if (unitesRestantes <= 0 || unitesCourantes > unitesRestantes) {
            throw new BusinessException("Les unités saisies dépassent le volume total amortissable restant.");
        }

        BigDecimal amortCumule = precedentes.isEmpty()
                ? BigDecimal.ZERO
                : valueOrZero(precedentes.get(precedentes.size() - 1).getAmortCumule());
        BigDecimal baseRestante = remainingUnitsBasis(immo, precedentes, amortCumule, reevaluation);
        BigDecimal dotation = unitesCourantes == unitesRestantes
                ? baseRestante
                : baseRestante.multiply(BigDecimal.valueOf(unitesCourantes))
                        .divide(BigDecimal.valueOf(unitesRestantes), 2, RoundingMode.HALF_UP);
        if (dotation.compareTo(BigDecimal.ZERO) < 0 || dotation.compareTo(baseRestante) > 0) {
            throw new BusinessException("La dotation calculée est invalide; vérifiez les données de réévaluation.");
        }

        PlanAmortissement ligne = ligneAnnee != null ? ligneAnnee : new PlanAmortissement();
        ligne.setImmobilisation(immo);
        ligne.setAnnee(annee);
        ligne.setUnitesOeuvre(unitesCourantes);
        ligne.setDotation(dotation);
        ligne.setAmortCumule(amortCumule.add(dotation).setScale(2, RoundingMode.HALF_UP));
        ligne.setVnc(baseRestante.subtract(dotation).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        ligne.setMethode("UNITE_OEUVRE");
        ligne.setCreatedAt(LocalDateTime.now());
        planRepo.saveAndFlush(ligne);
        return getPlan(immobilisationId);
    }

    private BigDecimal remainingUnitsBasis(
            Immobilisation immo,
            List<PlanAmortissement> precedentes,
            BigDecimal amortCumule,
            Reevaluation reevaluation) {
        if (reevaluation == null || reevaluation.getDateReevaluation() == null) {
            return valueOrZero(immo.getValeur()).subtract(amortCumule).max(BigDecimal.ZERO);
        }
        BigDecimal base = valueOrZero(reevaluation.getNouvelleValeur());
        for (PlanAmortissement ligne : precedentes) {
            if (ligne.getAnnee() > reevaluation.getDateReevaluation().getYear()) {
                base = base.subtract(valueOrZero(ligne.getDotation()));
            }
        }
        return base.max(BigDecimal.ZERO);
    }

    private long sumUnits(List<PlanAmortissement> lignes) {
        try {
            long total = 0;
            for (PlanAmortissement ligne : lignes) {
                total = Math.addExact(total, ligne.getUnitesOeuvre() == null ? 0 : ligne.getUnitesOeuvre());
            }
            return total;
        } catch (ArithmeticException ex) {
            throw new BusinessException("Le cumul des unités d'œuvre dépasse la capacité autorisée.");
        }
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    public byte[] generatePdf(Long immobilisationId) throws IOException {
        Immobilisation immo = immobilisationRepo.findById(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + immobilisationId));

        List<PlanAmortissementResponse> plan = getPlan(immobilisationId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdfDoc = new PdfDocument(writer);
        Document document = new Document(pdfDoc);

        PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        PdfFont regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

        // ─── Titre ───────────────────────────────────────────────────────────
        Paragraph title = new Paragraph("PLAN D'AMORTISSEMENT")
                .setFont(boldFont).setFontSize(16).setTextAlignment(TextAlignment.CENTER);
        document.add(title);

        Paragraph subtitle = new Paragraph("Immobilisation : " + immo.getLibelle())
                .setFont(regularFont).setFontSize(11).setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(8).setMarginBottom(8);
        document.add(subtitle);

        // ─── Informations générales ──────────────────────────────────────────
        Paragraph info = new Paragraph()
                .setFont(regularFont).setFontSize(10);
        info.add("Code : " + immo.getCodeFull() + " | ")
            .add("Date acquisition : " + immo.getDateAcquisition() + " | ")
            .add("Valeur : " + immo.getValeur() + " | ")
            .add("Méthode : " + immo.getMethodeAmortissement());
        document.add(info);

        Paragraph generated = new Paragraph("Généré le " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                .setFont(regularFont).setFontSize(9).setTextAlignment(TextAlignment.RIGHT)
                .setMarginBottom(16);
        document.add(generated);

        // ─── Tableau d'amortissement ─────────────────────────────────────────
        Table table = new Table(UnitValue.createPercentArray(5)).useAllAvailableWidth();

        // Entêtes
        String[] headers = {"Année", "Dotation", "Amortissement Cumulé", "VNC", "Méthode"};
        for (String header : headers) {
            Cell cell = new Cell().add(new Paragraph(header)
                    .setFont(boldFont).setFontSize(10))
                    .setBackgroundColor(com.itextpdf.kernel.colors.ColorConstants.LIGHT_GRAY)
                    .setTextAlignment(TextAlignment.CENTER);
            table.addCell(cell);
        }

        // Données
        for (PlanAmortissementResponse ligne : plan) {
            table.addCell(createCell(String.valueOf(ligne.getAnnee()), TextAlignment.CENTER));
            table.addCell(createCell(formatMoney(ligne.getDotation()), TextAlignment.RIGHT));
            table.addCell(createCell(formatMoney(ligne.getAmortCumule()), TextAlignment.RIGHT));
            table.addCell(createCell(formatMoney(ligne.getVnc()), TextAlignment.RIGHT));
            table.addCell(createCell(ligne.getMethode(), TextAlignment.CENTER));
        }

        document.add(table);
        document.close();

        return baos.toByteArray();
    }

    private Cell createCell(String content, TextAlignment alignment) {
        return new Cell().add(new Paragraph(content).setTextAlignment(alignment))
                .setTextAlignment(alignment);
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format("%.2f", amount);
    }
}
