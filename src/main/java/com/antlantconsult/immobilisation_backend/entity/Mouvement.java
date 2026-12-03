package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mouvements")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mouvement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "type_mouvement", nullable = false, length = 50)
    private String typeMouvement;

    // SQL : DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    @Column(name = "date_mouvement", nullable = false, columnDefinition = "DATETIME2")
    private LocalDateTime dateMouvement;

    // Noms exacts des colonnes SQL : origine_geo, destination_geo
    @Column(name = "origine_geo", columnDefinition = "NVARCHAR(10)")
    private String origineGeo;

    @Column(name = "destination_geo", columnDefinition = "NVARCHAR(10)")
    private String destinationGeo;

    @Column(name = "commentaire", length = 1000)
    private String commentaire;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;
}
