package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ReevaluationCreateRequest {
    @NotNull
    @Positive
    private Long      immobilisationId;
    @NotNull
    @PastOrPresent
    private LocalDate dateReevaluation;
    /** IFRS, PCG */
    @Pattern(regexp = "IFRS|PCG")
    @Size(max = 10)
    private String    normeAppliquee;
    @NotNull
    @DecimalMin("0.0")
    private BigDecimal nouvelleValeur;
    @Size(max = 1000)
    private String    commentaire;
}
