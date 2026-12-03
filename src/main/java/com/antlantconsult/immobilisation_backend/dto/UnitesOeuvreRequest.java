package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UnitesOeuvreRequest {
    @NotNull
    @Min(1900)
    private Integer annee;

    @NotNull
    @PositiveOrZero
    private Long unitesRealisees;
}
