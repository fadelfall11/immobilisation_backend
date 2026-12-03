package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MouvementResponse {
    private Long   id;
    private Long   immobilisationId;
    private String immobilisationCodeFull;
    private String typeMouvement;
    private LocalDateTime dateMouvement;
    private String origineGeo;
    private String destinationGeo;
    private String commentaire;
    private LocalDateTime createdAt;
}
