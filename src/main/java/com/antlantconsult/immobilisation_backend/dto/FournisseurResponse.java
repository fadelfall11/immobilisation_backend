package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class FournisseurResponse {
    private Integer id;
    private String  nom;
    private String  adresse;
    private String  email;
    private String  telephone;
    private String  contactName;
    private LocalDateTime createdAt;
}
