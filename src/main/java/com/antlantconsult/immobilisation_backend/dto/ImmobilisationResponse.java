package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ImmobilisationResponse {
    private Long   id;
    private String codeFull;
    private String geoCode;
    private String analyticCode;
    private String natureCode;
    private String sequenceCode;
    private String barcodeValue;
    private String currentGeoCode;
    private Long locationId;
    private String locationCode;
    private String locationLabel;
    private String locationType;
    private String locationPath;
    private String libelle;
    private String etat;
    private String description;
    private LocalDate dateAcquisition;
    private BigDecimal valeur;
    private BigDecimal tauxAmortissement;
    private String methodeAmortissement;
    private Long totalUnitesOeuvre;
    // Libellés enrichis via @ManyToOne read-only
    private String geoLibelle;
    private String analyticLibelle;
    private String natureLibelle;
    private String fournisseurNom;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
