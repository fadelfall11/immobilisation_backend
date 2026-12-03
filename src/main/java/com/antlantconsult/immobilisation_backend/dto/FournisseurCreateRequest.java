package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class FournisseurCreateRequest {
    @NotBlank
    @Size(max = 150)
    private String nom;
    @Size(max = 255)
    private String adresse;
    @Email
    @Size(max = 100)
    private String email;
    @Size(max = 20)
    private String telephone;
    @Size(max = 100)
    private String contactName;
}
