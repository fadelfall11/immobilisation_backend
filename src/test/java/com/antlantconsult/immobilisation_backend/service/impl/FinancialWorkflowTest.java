package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.CessionCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.CessionResponse;
import com.antlantconsult.immobilisation_backend.dto.UnitesOeuvreRequest;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.PlanAmortissement;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.CessionRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ReevaluationRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FinancialWorkflowTest {

    @Test
    void enregistrerUnitesOeuvre_shouldCalculateAnnualDepreciationFromActualUnits() {
        Immobilisation asset = Immobilisation.builder()
                .id(1L)
                .valeur(new BigDecimal("10000.00"))
                .dateAcquisition(LocalDate.of(LocalDate.now().getYear(), 1, 1))
                .methodeAmortissement("UNITE_OEUVRE")
                .totalUnitesOeuvre(1000L)
                .etat("EN_SERVICE")
                .build();
        ImmobilisationRepository assets = mock(ImmobilisationRepository.class);
        when(assets.findByIdForUpdate(1L)).thenReturn(Optional.of(asset));

        List<PlanAmortissement> stored = new ArrayList<>();
        PlanAmortissementRepository plans = mock(PlanAmortissementRepository.class);
        when(plans.findByImmobilisationIdOrderByAnneeAsc(1L)).thenAnswer(invocation -> List.copyOf(stored));
        when(plans.saveAndFlush(any(PlanAmortissement.class))).thenAnswer(invocation -> {
            PlanAmortissement row = invocation.getArgument(0);
            stored.add(row);
            return row;
        });
        AmortissementRepository manualAmortissements = mock(AmortissementRepository.class);
        when(manualAmortissements.existsByImmobilisationId(1L)).thenReturn(false);
        ReevaluationRepository reevaluations = mock(ReevaluationRepository.class);
        when(reevaluations.findFirstByImmobilisationIdOrderByDateReevaluationDesc(1L))
                .thenReturn(Optional.empty());

        PlanAmortissementServiceImpl service = new PlanAmortissementServiceImpl(
                plans, assets, new AmortissementCalculService(plans, reevaluations, manualAmortissements),
                reevaluations, manualAmortissements);
        int currentYear = LocalDate.now().getYear();

        service.enregistrerUnitesOeuvre(1L, UnitesOeuvreRequest.builder()
                .annee(currentYear)
                .unitesRealisees(250L)
                .build());

        assertThat(stored).hasSize(1);
        assertThat(stored.get(0).getUnitesOeuvre()).isEqualTo(250L);
        assertThat(stored.get(0).getDotation()).isEqualByComparingTo("2500.00");
        assertThat(stored.get(0).getVnc()).isEqualByComparingTo("7500.00");
    }

    @Test
    void creerCession_shouldUseTheLatestPlanVncAndMarkAssetDisposed() {
        Immobilisation asset = Immobilisation.builder()
                .id(1L)
                .codeFull("ASSET-1")
                .valeur(new BigDecimal("1000.00"))
                .dateAcquisition(LocalDate.of(2020, 1, 1))
                .etat("EN_SERVICE")
                .build();
        ImmobilisationRepository assets = mock(ImmobilisationRepository.class);
        when(assets.findByIdForUpdate(1L)).thenReturn(Optional.of(asset));
        when(assets.save(any(Immobilisation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CessionRepository cessions = mock(CessionRepository.class);
        when(cessions.existsByImmobilisationId(1L)).thenReturn(false);
        when(cessions.save(any())).thenAnswer(invocation -> {
            com.antlantconsult.immobilisation_backend.entity.Cession row = invocation.getArgument(0);
            row.setId(5L);
            return row;
        });
        PlanAmortissementRepository plans = mock(PlanAmortissementRepository.class);
        when(plans.findTopByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeDesc(1L, LocalDate.now().getYear()))
                .thenReturn(Optional.of(PlanAmortissement.builder()
                        .vnc(new BigDecimal("250.00"))
                        .build()));
        AmortissementRepository manualAmortissements = mock(AmortissementRepository.class);
        when(manualAmortissements.existsByImmobilisationId(1L)).thenReturn(false);

        CessionServiceImpl service =
                new CessionServiceImpl(cessions, assets, plans, manualAmortissements);
        CessionCreateRequest request = CessionCreateRequest.builder()
                .immobilisationId(1L)
                .dateCession(LocalDate.now())
                .typeSortie("VENTE")
                .prixCession(new BigDecimal("1000.00"))
                .build();

        CessionResponse response = service.creerCession(request, 7);

        assertThat(response.getVncCession()).isEqualByComparingTo("250.00");
        assertThat(response.getGainPerte()).isEqualByComparingTo("750.00");
        assertThat(asset.getEtat()).isEqualTo("CEDE");
        verify(cessions).save(any());
    }
}
