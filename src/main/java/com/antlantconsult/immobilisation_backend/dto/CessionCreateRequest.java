package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class CessionCreateRequest {
    @NotNull
    @Positive
    private Long   immobilisationId;
    @NotNull
    @PastOrPresent
    private LocalDate dateCession;
    /** VENTE, REBUT, DEMANTELEMENT, DON */
    @NotBlank
    @Pattern(regexp = "VENTE|REBUT|DEMANTELEMENT|DON")
    private String typeSortie;
    @DecimalMin("0.0")
    private BigDecimal prixCession;
    @Size(max = 500)
    private String motif;
    @Size(max = 100)
    private String documentRef;
}
