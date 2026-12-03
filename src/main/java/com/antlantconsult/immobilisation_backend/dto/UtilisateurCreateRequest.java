package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UtilisateurCreateRequest {
    @NotBlank(message = "Le nom d'utilisateur est requis")
    @Size(min = 3, max = 50)
    private String username;

    @NotBlank(message = "L'email est requis")
    @Email(message = "L'email doit être valide")
    @Size(max = 100)
    private String email;

    @NotBlank(message = "Le mot de passe est requis")
    @Size(min = 8, max = 100)
    private String motPasse;

    @NotBlank(message = "Le nom est requis")
    @Size(max = 100)
    private String nom;

    @NotBlank(message = "Le prénom est requis")
    @Size(max = 100)
    private String prenom;

    @NotBlank(message = "Le rôle est requis")
    @Pattern(regexp = "ADMIN|FINANCE|INVENTAIRE", message = "Rôle non autorisé")
    private String role;
}
