package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class InventaireLigneResponse {
    private Long    id;
    private Long    sessionId;
    private Long    immobilisationId;
    private String  immobilisationLibelle;
    private String  immobilisationCode;
    private String  currentGeoCode;
    private Boolean present;
    private String  qrCodeScanne;
    private Boolean ecartConstate;
    private String  remarques;
    private LocalDateTime dateScan;
}
