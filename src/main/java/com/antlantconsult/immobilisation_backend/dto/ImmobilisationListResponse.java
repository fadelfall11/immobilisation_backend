package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ImmobilisationListResponse {
    private Long   id;
    private String codeFull;
    private String barcodeValue;
    private String libelle;
    private String etat;
    private LocalDate dateAcquisition;
    private BigDecimal valeur;
    private String currentGeoCode;
    private Long locationId;
    private String locationCode;
    private String locationLabel;
    private String locationType;
    private String locationPath;
    private String geoCode;
    private String analyticCode;
    private String natureCode;
    private BigDecimal tauxAmortissement;
    private String methodeAmortissement;
    private String geoLibelle;
}
