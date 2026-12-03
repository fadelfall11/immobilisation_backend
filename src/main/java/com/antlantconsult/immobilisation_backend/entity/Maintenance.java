package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "maintenance")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Maintenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "type_maintenance", length = 50)
    private String typeMaintenance;

    @Column(name = "date_intervention")
    private LocalDate dateIntervention;

    @Column(name = "prestataire", length = 200)
    private String prestataire;

    @Column(name = "cout", precision = 18, scale = 2)
    private BigDecimal cout;

    @Column(name = "commentaire", length = 1000)
    private String commentaire;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;
}
