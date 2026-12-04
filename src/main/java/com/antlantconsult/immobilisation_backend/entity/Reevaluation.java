package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "reevaluations")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reevaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "date_reevaluation", nullable = false)
    private LocalDate dateReevaluation;

    /** IFRS, PCG */
    @Column(name = "norme_appliquee", length = 10)
    private String normeAppliquee;

    @Column(name = "ancienne_valeur", precision = 18, scale = 2)
    private BigDecimal ancienneValeur;

    @Column(name = "nouvelle_valeur", precision = 18, scale = 2)
    private BigDecimal nouvelleValeur;

    @Column(name = "ecart_reevaluation", precision = 18, scale = 2)
    private BigDecimal ecartReevaluation;

    @Column(name = "commentaire", length = 1000)
    private String commentaire;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
