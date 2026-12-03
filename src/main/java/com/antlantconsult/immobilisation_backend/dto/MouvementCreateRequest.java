package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MouvementCreateRequest {

    @NotNull(message = "L'ID immobilisation est requis")
    @Positive(message = "L'ID immobilisation doit être positif")
    private Long immobilisationId;

    @NotBlank(message = "Le type de mouvement est requis")
    @Size(max = 50)
    private String typeMouvement;

    @Size(min = 1, max = 10, message = "Le code géo d'origine doit contenir entre 1 et 10 caractères")
    private String origineGeo;

    @Size(min = 1, max = 10, message = "Le code géo de destination doit contenir entre 1 et 10 caractères")
    private String destinationGeo;

    @Size(max = 1000)
    private String commentaire;
}
