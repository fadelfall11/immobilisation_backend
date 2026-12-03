package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileUpdateRequest {
    @NotBlank(message = "Le nom est requis")
    @Size(min = 1, max = 100)
    private String nom;

    @NotBlank(message = "Le prénom est requis")
    @Size(min = 1, max = 100)
    private String prenom;

    @Size(max = 100, message = "Le mot de passe actuel ne peut pas dépasser 100 caractères")
    private String motPasseActuel;

    @Size(min = 8, max = 100, message = "Le mot de passe doit faire au moins 8 caractères")
    private String nouveauMotPasse;
}
