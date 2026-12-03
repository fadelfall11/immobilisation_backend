package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.PlanAmortissement;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ReevaluationRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class AmortissementCalculServiceTest {

    @Test
    void genererPlan_shouldSpreadLinearDepreciationAcrossUsefulLife() {
        PlanAmortissementRepository plans = mock(PlanAmortissementRepository.class);
        when(plans.existsByImmobilisationId(1L)).thenReturn(false);
        when(plans.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AmortissementCalculService service = service(plans);

        List<PlanAmortissement> result = service.genererPlan(asset());

        assertThat(result).hasSize(5);
        assertThat(result).extracting(PlanAmortissement::getAnnee)
                .containsExactly(2020, 2021, 2022, 2023, 2024);
        assertThat(result).extracting(PlanAmortissement::getDotation)
                .containsOnly(new BigDecimal("200.00"));
        assertThat(result.get(4).getVnc()).isEqualByComparingTo("0.00");
    }

    @Test
    void recalculerProspectivement_shouldPreservePastAndReplaceOnlyFutureRows() {
        PlanAmortissementRepository plans = mock(PlanAmortissementRepository.class);
        when(plans.findByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeAsc(1L, 2022))
                .thenReturn(List.of(
                        row(2020, "200", "200", "800"),
                        row(2021, "200", "400", "600"),
                        row(2022, "200", "600", "400")));
        List<PlanAmortissement> future = List.of(
                row(2023, "200", "800", "200"),
                row(2024, "200", "1000", "0"));
        when(plans.findByImmobilisationIdAndAnneeGreaterThanOrderByAnneeAsc(1L, 2022))
                .thenReturn(future);
        when(plans.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        AmortissementCalculService service = service(plans);

        List<PlanAmortissement> result =
                service.recalculerProspectivement(asset(), LocalDate.of(2022, 7, 1));

        assertThat(result).hasSize(2);
        assertThat(result).extracting(PlanAmortissement::getAnnee).containsExactly(2023, 2024);
        assertThat(result).extracting(PlanAmortissement::getDotation)
                .containsOnly(new BigDecimal("200.00"));
        assertThat(result.get(1).getVnc()).isEqualByComparingTo("0.00");
        verify(plans).deleteAll(future);
        verify(plans).flush();
    }

    private AmortissementCalculService service(PlanAmortissementRepository plans) {
        ReevaluationRepository reevaluations = mock(ReevaluationRepository.class);
        when(reevaluations.findFirstByImmobilisationIdOrderByDateReevaluationDesc(1L))
                .thenReturn(Optional.empty());
        AmortissementRepository amortissements = mock(AmortissementRepository.class);
        when(amortissements.existsByImmobilisationId(1L)).thenReturn(false);
        return new AmortissementCalculService(plans, reevaluations, amortissements);
    }

    private Immobilisation asset() {
        return Immobilisation.builder()
                .id(1L)
                .valeur(new BigDecimal("1000.00"))
                .tauxAmortissement(new BigDecimal("20.00"))
                .methodeAmortissement("LINEAIRE")
                .dateAcquisition(LocalDate.of(2020, 1, 1))
                .etat("EN_SERVICE")
                .build();
    }

    private PlanAmortissement row(int year, String depreciation, String accumulated, String vnc) {
        return PlanAmortissement.builder()
                .immobilisation(asset())
                .annee(year)
                .dotation(new BigDecimal(depreciation))
                .amortCumule(new BigDecimal(accumulated))
                .vnc(new BigDecimal(vnc))
                .methode("LINEAIRE")
                .build();
    }
}
