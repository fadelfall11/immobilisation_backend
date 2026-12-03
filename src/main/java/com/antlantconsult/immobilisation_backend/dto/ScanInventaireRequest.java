package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ScanInventaireRequest {
    @NotNull
    @Positive
    private Long   sessionId;
    @NotBlank
    @Size(max = 100)
    private String qrCodeScanne;
    @Size(max = 500)
    private String remarques;
}
