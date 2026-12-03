package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "plans_amortissement")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanAmortissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "annee", nullable = false)
    private Integer annee;

    @Column(name = "dotation", precision = 18, scale = 2)
    private BigDecimal dotation;

    @Column(name = "amort_cumule", precision = 18, scale = 2)
    private BigDecimal amortCumule;

    @Column(name = "vnc", precision = 18, scale = 2)
    private BigDecimal vnc;

    @Column(name = "methode", length = 30)
    private String methode;

    @Column(name = "unites_oeuvre")
    private Long unitesOeuvre;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;
}
