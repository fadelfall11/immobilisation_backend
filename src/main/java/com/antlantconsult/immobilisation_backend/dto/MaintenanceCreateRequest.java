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
public class MaintenanceCreateRequest {
    @NotNull(message = "L'ID immobilisation est requis")
    @Positive(message = "L'ID immobilisation doit être positif")
    private Long immobilisationId;

    @NotBlank(message = "Le type de maintenance est requis")
    @Size(min = 1, max = 50, message = "Le type de maintenance doit faire entre 1 et 50 caractères")
    private String typeMaintenance;

    @NotNull(message = "La date d'intervention est requise")
    @PastOrPresent(message = "La date d'intervention ne peut pas être dans le futur")
    private LocalDate dateIntervention;

    @NotNull(message = "Le coût est requis")
    @Positive(message = "Le coût doit être positif")
    private BigDecimal cout;

    @Size(max = 200, message = "Le prestataire doit faire maximum 200 caractères")
    private String prestataire;

    @Size(max = 1000, message = "Le commentaire doit faire maximum 1000 caractères")
    private String commentaire;
}
