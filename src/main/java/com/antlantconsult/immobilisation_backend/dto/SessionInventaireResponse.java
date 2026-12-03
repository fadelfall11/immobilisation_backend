package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class SessionInventaireResponse {
    private Long      id;
    private String    libelle;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private String    statut;
    private Double    tauxInventaire;
    private Integer   totalActifs;
    private Integer   actifsScannes;
    private LocalDateTime createdAt;
}
