package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImmobilisationCreateRequest {
    @Size(min = 1, max = 10, message = "Le code géo doit contenir entre 1 et 10 caractères")
    private String geoCode;

    private Long locationId;

    @NotBlank(message = "Le code analytique est requis")
    @Size(min = 1, max = 2, message = "Le code analytique doit contenir entre 1 et 2 caractères")
    private String analyticCode;

    @NotBlank(message = "Le code nature est requis")
    @Size(min = 1, max = 2, message = "Le code nature doit contenir entre 1 et 2 caractères")
    private String natureCode;

    @NotBlank(message = "Le libellé est requis")
    @Size(min = 1, max = 200, message = "Le libellé doit faire entre 1 et 200 caractères")
    private String libelle;

    @Size(max = 500, message = "La description doit faire maximum 500 caractères")
    private String description;

    @NotNull(message = "La date d'acquisition est requise")
    @PastOrPresent(message = "La date d'acquisition ne peut pas être dans le futur")
    private LocalDate dateAcquisition;

    @NotNull(message = "La valeur est requise")
    @Positive(message = "La valeur doit être positive")
    private Double valeur;

    @DecimalMin(value = "0.0", message = "Le taux d'amortissement doit être >= 0")
    @DecimalMax(value = "100.0", message = "Le taux d'amortissement doit être <= 100")
    private Double tauxAmortissement;

    @NotBlank(message = "La méthode d'amortissement est requise")
    @Pattern(regexp = "(?i)LINEAIRE|DEGRESSIF|UNITE_OEUVRE", message = "Méthode d'amortissement non supportée")
    private String methodeAmortissement;

    @Positive(message = "Le volume total d'unités d'œuvre doit être positif")
    private Long totalUnitesOeuvre;

    private Boolean clearLocation;

    private Integer fournisseurId;

    @Size(max = 20, message = "Le préfixe de code barre doit faire maximum 20 caractères")
    private String barcodePrefix;
}
