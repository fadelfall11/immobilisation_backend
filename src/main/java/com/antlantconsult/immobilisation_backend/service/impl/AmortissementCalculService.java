package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.PlanAmortissement;
import com.antlantconsult.immobilisation_backend.entity.Reevaluation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ReevaluationRepository;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AmortissementCalculService {

    private final PlanAmortissementRepository planRepo;
    private final ReevaluationRepository reevaluationRepository;
    private final AmortissementRepository amortissementRepository;

    @Transactional
    public List<PlanAmortissement> genererPlan(Immobilisation immo) {
        validateValue(immo);
        String methode = normalizeMethod(immo);
        if ("UNITE_OEUVRE".equals(methode)) {
            throw new BusinessException(
                    "Pour UNITE_OEUVRE, saisissez les unités réellement consommées avec l'endpoint /unites-oeuvre.");
        }
        if (planRepo.existsByImmobilisationId(immo.getId())) {
            throw new BusinessException(
                    "Un plan existe déjà; utilisez le recalcul prospectif pour ne pas modifier les exercices passés.");
        }
        if (amortissementRepository.existsByImmobilisationId(immo.getId())) {
            throw new BusinessException(
                    "Des amortissements manuels existent; réconciliez-les avant de générer un plan automatique.");
        }

        BigDecimal taux = getRate(immo);
        int duree = usefulLife(taux);
        int anneeDebut = acquisitionYear(immo, LocalDate.now().getYear());
        return saveRows(immo, anneeDebut, duree, immo.getValeur(), BigDecimal.ZERO, taux, methode);
    }

    @Transactional
    public List<PlanAmortissement> recalculerProspectivement(Immobilisation immo, LocalDate dateEffet) {
        validateValue(immo);
        String methode = normalizeMethod(immo);
        if (amortissementRepository.existsByImmobilisationId(immo.getId())) {
            throw new BusinessException(
                    "Des amortissements manuels existent; réconciliez-les avant de recalculer le plan.");
        }
        int anneeAncre = dateEffet.getYear();
        List<PlanAmortissement> passe = planRepo
                .findByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeAsc(immo.getId(), anneeAncre);
        List<PlanAmortissement> futur = planRepo
                .findByImmobilisationIdAndAnneeGreaterThanOrderByAnneeAsc(immo.getId(), anneeAncre);
        if (!futur.isEmpty()) {
            planRepo.deleteAll(futur);
            planRepo.flush();
        }

        if ("UNITE_OEUVRE".equals(methode)) {
            return passe;
        }

        BigDecimal taux = getRate(immo);
        int dureeTotale = usefulLife(taux);
        int anneesEcoulees = Math.max(0, anneeAncre - acquisitionYear(immo, anneeAncre) + 1);
        int dureeRestante = Math.max(0, dureeTotale - anneesEcoulees);
        if (dureeRestante == 0) {
            return passe;
        }

        BigDecimal amortCumule = passe.isEmpty()
                ? BigDecimal.ZERO
                : valueOrZero(passe.get(passe.size() - 1).getAmortCumule());
        BigDecimal baseRestante = remainingBasis(immo, passe, anneeAncre, amortCumule);
        if (baseRestante.compareTo(BigDecimal.ZERO) <= 0) {
            return passe;
        }

        List<PlanAmortissement> nouvellesLignes = buildRows(
                immo, anneeAncre + 1, dureeRestante, baseRestante, amortCumule, taux, methode);
        return saveRows(nouvellesLignes);
    }

    private BigDecimal remainingBasis(
            Immobilisation immo,
            List<PlanAmortissement> passe,
            int anneeAncre,
            BigDecimal amortCumule) {
        Reevaluation derniere = reevaluationRepository
                .findFirstByImmobilisationIdOrderByDateReevaluationDesc(immo.getId())
                .filter(r -> r.getDateReevaluation() != null && r.getDateReevaluation().getYear() <= anneeAncre)
                .orElse(null);
        if (derniere == null) {
            return immo.getValeur().subtract(amortCumule).max(BigDecimal.ZERO);
        }

        BigDecimal base = valueOrZero(derniere.getNouvelleValeur());
        for (PlanAmortissement ligne : passe) {
            if (ligne.getAnnee() > derniere.getDateReevaluation().getYear()) {
                base = base.subtract(valueOrZero(ligne.getDotation()));
            }
        }
        return base.max(BigDecimal.ZERO);
    }

    private List<PlanAmortissement> saveRows(
            Immobilisation immo,
            int anneeDebut,
            int duree,
            BigDecimal base,
            BigDecimal amortCumule,
            BigDecimal taux,
            String methode) {
        return saveRows(buildRows(immo, anneeDebut, duree, base, amortCumule, taux, methode));
    }

    private List<PlanAmortissement> buildRows(
            Immobilisation immo,
            int anneeDebut,
            int duree,
            BigDecimal base,
            BigDecimal amortCumule,
            BigDecimal taux,
            String methode) {
        List<PlanAmortissement> lignes = new ArrayList<>();
        BigDecimal restant = base.setScale(2, RoundingMode.HALF_UP);
        BigDecimal cumule = amortCumule.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tauxFraction = taux.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);

        for (int i = 0; i < duree && restant.compareTo(BigDecimal.ZERO) > 0; i++) {
            BigDecimal dotation;
            int periodesRestantes = duree - i;
            if ("DEGRESSIF".equals(methode)) {
                double coefficient = duree <= 3 ? 1.25 : duree <= 6 ? 1.75 : 2.25;
                BigDecimal tauxDegressif = tauxFraction.multiply(BigDecimal.valueOf(coefficient));
                BigDecimal dotationDegressive = restant.multiply(tauxDegressif).setScale(2, RoundingMode.HALF_UP);
                BigDecimal dotationLineaire = restant.divide(
                        BigDecimal.valueOf(periodesRestantes), 2, RoundingMode.HALF_UP);
                dotation = dotationLineaire.compareTo(dotationDegressive) > 0
                        ? dotationLineaire : dotationDegressive;
            } else {
                dotation = restant.divide(
                        BigDecimal.valueOf(periodesRestantes), 2, RoundingMode.HALF_UP);
            }
            if (dotation.compareTo(restant) > 0) {
                dotation = restant;
            }
            cumule = cumule.add(dotation).setScale(2, RoundingMode.HALF_UP);
            restant = restant.subtract(dotation).setScale(2, RoundingMode.HALF_UP);

            lignes.add(PlanAmortissement.builder()
                    .immobilisation(immo)
                    .annee(anneeDebut + i)
                    .dotation(dotation)
                    .amortCumule(cumule)
                    .vnc(restant)
                    .methode(methode)
                    .createdAt(LocalDateTime.now())
                    .build());
        }
        return lignes;
    }

    private List<PlanAmortissement> saveRows(List<PlanAmortissement> lignes) {
        if (lignes.isEmpty()) {
            return List.of();
        }
        List<PlanAmortissement> saved = planRepo.saveAll(lignes);
        log.info("Plan d'amortissement généré : {} lignes pour l'immobilisation {}",
                saved.size(), saved.get(0).getImmobilisation().getId());
        return saved;
    }

    private void validateValue(Immobilisation immo) {
        if (immo.getValeur() == null || immo.getValeur().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("La valeur de l'immobilisation doit être strictement positive.");
        }
        if (immo.getDeletedAt() != null || "CEDE".equals(immo.getEtat())) {
            throw new BusinessException("Une immobilisation supprimée ou cédée ne peut pas être amortie.");
        }
    }

    private String normalizeMethod(Immobilisation immo) {
        String methode = immo.getMethodeAmortissement() == null
                ? "LINEAIRE"
                : immo.getMethodeAmortissement().trim().toUpperCase(Locale.ROOT);
        if (!List.of("LINEAIRE", "DEGRESSIF", "UNITE_OEUVRE").contains(methode)) {
            throw new BusinessException("Méthode d'amortissement non supportée: " + methode);
        }
        if (!"UNITE_OEUVRE".equals(methode)) {
            getRate(immo);
        } else if (immo.getTotalUnitesOeuvre() == null || immo.getTotalUnitesOeuvre() <= 0) {
            throw new BusinessException("Le total d'unités d'œuvre doit être positif.");
        }
        return methode;
    }

    private BigDecimal getRate(Immobilisation immo) {
        BigDecimal taux = immo.getTauxAmortissement();
        if (taux == null || taux.compareTo(BigDecimal.ZERO) <= 0 || taux.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Le taux d'amortissement doit être compris entre 0 et 100.");
        }
        return taux;
    }

    private int usefulLife(BigDecimal taux) {
        return BigDecimal.valueOf(100).divide(taux, 0, RoundingMode.CEILING).intValueExact();
    }

    private int acquisitionYear(Immobilisation immo, int fallbackYear) {
        return immo.getDateAcquisition() != null ? immo.getDateAcquisition().getYear() : fallbackYear;
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
