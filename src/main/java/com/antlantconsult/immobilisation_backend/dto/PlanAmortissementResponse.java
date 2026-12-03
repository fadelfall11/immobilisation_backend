package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class PlanAmortissementResponse {
    private Long       id;
    private Long       immobilisationId;
    private Integer    annee;
    private BigDecimal dotation;
    private BigDecimal amortCumule;
    private BigDecimal vnc;
    private String     methode;
    private Long       unitesOeuvre;
    private LocalDateTime createdAt;
}
