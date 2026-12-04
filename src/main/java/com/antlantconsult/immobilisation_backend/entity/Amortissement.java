package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "amortissements")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Amortissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "date_calcul", nullable = false)
    private LocalDate dateCalcul;

    @Column(name = "montant_amorti", nullable = false, precision = 18, scale = 2)
    private BigDecimal montantAmorti;

    @Column(name = "valeur_nette", precision = 18, scale = 2)
    private BigDecimal valeurNette;

    // Format YYYY-MM (CHAR 7)
    @Column(name = "periode", columnDefinition = "VARCHAR(7)")
    private String periode;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
