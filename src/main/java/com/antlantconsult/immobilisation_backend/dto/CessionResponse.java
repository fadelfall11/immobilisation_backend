package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class CessionResponse {
    private Long   id;
    private Long   immobilisationId;
    private String immobilisationLibelle;
    private String immobilisationCode;
    private LocalDate dateCession;
    private String typeSortie;
    private BigDecimal prixCession;
    private BigDecimal vncCession;
    private BigDecimal gainPerte;
    private String motif;
    private String documentRef;
    private LocalDateTime createdAt;
}
