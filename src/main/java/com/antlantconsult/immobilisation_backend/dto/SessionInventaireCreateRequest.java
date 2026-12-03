package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class SessionInventaireCreateRequest {
    @NotBlank
    @Size(max = 200)
    private String    libelle;
    @NotNull
    private LocalDate dateDebut;
    @Positive
    private Long      locationId;
}

