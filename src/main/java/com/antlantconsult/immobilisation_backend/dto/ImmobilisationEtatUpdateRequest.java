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
public class ImmobilisationEtatUpdateRequest {
    @NotBlank(message = "L'état est requis")
    @Size(max = 50, message = "L'état doit faire maximum 50 caractères")
    private String etat;
}
