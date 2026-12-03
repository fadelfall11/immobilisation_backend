package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetLocationCreateRequest {

    @NotBlank(message = "Le code de localisation est requis")
    @Size(max = 50, message = "Le code de localisation doit faire maximum 50 caractères")
    private String code;

    @NotBlank(message = "Le libellé est requis")
    @Size(max = 160, message = "Le libellé doit faire maximum 160 caractères")
    private String label;

    @NotBlank(message = "Le type de localisation est requis")
    @Pattern(regexp = "SITE|BUILDING|FLOOR|ROOM", message = "Le type de localisation est invalide")
    private String locationType;

    private Long parentId;

    @Size(max = 10, message = "Le code géographique doit faire maximum 10 caractères")
    private String geoCode;

    @Builder.Default
    private Integer sortOrder = 0;
}
