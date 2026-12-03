package com.antlantconsult.immobilisation_backend.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class UtilisateurResponse {
    private Integer id;
    private String  username;
    private String  nom;
    private String  prenom;
    private String  email;
    private String  role;
    private Boolean actif;
    private LocalDateTime dernierLogin;
    private LocalDateTime createdAt;
}
