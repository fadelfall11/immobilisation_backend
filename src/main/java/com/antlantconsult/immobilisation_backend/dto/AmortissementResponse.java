package com.antlantconsult.immobilisation_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AmortissementResponse {
    private Long id;
    private Long immobilisationId;
    private String periode;
    private BigDecimal montantAmorti;
    private BigDecimal valeurNette;
    private LocalDate dateCalcul;
    private LocalDateTime createdAt;
}
