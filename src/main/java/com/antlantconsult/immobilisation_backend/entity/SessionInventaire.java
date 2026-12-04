package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "sessions_inventaire")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionInventaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "libelle", nullable = false, length = 200)
    private String libelle;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "responsable_id")
    private Integer responsableId;

    /** EN_COURS, CLOTURE */
    @Column(name = "statut", length = 20)
    @Builder.Default
    private String statut = "EN_COURS";

    @Column(name = "taux_inventaire")
    private Double tauxInventaire;

    @Column(name = "total_actifs")
    private Integer totalActifs;

    @Column(name = "actifs_scannes")
    private Integer actifsScannes;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
