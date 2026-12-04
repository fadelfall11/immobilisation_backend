package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Entité Utilisateur.
 * Les colonnes mot_passe, actif, prenom, dernier_login sont ajoutées
 * via le script src/main/resources/db/migration_utilisateurs.sql
 * à exécuter une seule fois en base avant le premier démarrage.
 */
@Entity
@Table(name = "utilisateurs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "nom", length = 200)
    private String nom;

    @Column(name = "prenom", length = 200)
    private String prenom;

    @Column(name = "email", length = 200, unique = true)
    private String email;

    @Column(name = "mot_passe")
    private String motPasse;

    @Column(name = "role", length = 50)
    private String role;

    @Column(name = "actif")
    @Builder.Default
    private Boolean actif = true;

    @Column(name = "dernier_login", columnDefinition = "TIMESTAMP")
    private LocalDateTime dernierLogin;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
