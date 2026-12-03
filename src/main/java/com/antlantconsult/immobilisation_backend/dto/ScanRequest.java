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
public class ScanRequest {
    @NotBlank(message = "Le code barre est requis")
    private String barcodeValue;

    @NotBlank(message = "Le nouveau code géo est requis")
    @Size(min = 1, max = 10, message = "Le code géo doit contenir entre 1 et 10 caractères")
    private String nouveauGeoCode;
}
