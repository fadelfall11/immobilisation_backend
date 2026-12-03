package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AmortissementCreateRequest {
    @NotNull(message = "L'ID immobilisation est requis")
    @Positive(message = "L'ID immobilisation doit être positif")
    private Long immobilisationId;

    @NotNull(message = "La date de calcul est requise")
    private LocalDate dateCalcul;

    @NotNull(message = "Le montant amorti est requis")
    @Positive(message = "Le montant amorti doit être positif")
    private BigDecimal montantAmorti;

    @NotNull(message = "La valeur nette est requise")
    @PositiveOrZero(message = "La valeur nette doit être >= 0")
    private BigDecimal valeurNette;

    @NotBlank(message = "La période est requise")
    @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "La période doit être au format YYYY-MM")
    private String periode;
}
