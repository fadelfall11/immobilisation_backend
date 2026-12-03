package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ReevaluationResponse {
    private Long   id;
    private Long   immobilisationId;
    private String immobilisationLibelle;
    private String immobilisationCode;
    private LocalDate dateReevaluation;
    private String normeAppliquee;
    private BigDecimal ancienneValeur;
    private BigDecimal nouvelleValeur;
    private BigDecimal ecartReevaluation;
    private String commentaire;
    private LocalDateTime createdAt;
}
