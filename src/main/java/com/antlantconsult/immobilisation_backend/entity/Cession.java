package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cessions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "immobilisation_id", nullable = false)
    private Immobilisation immobilisation;

    @Column(name = "date_cession", nullable = false)
    private LocalDate dateCession;

    /** VENTE, REBUT, DEMANTELEMENT, DON */
    @Column(name = "type_sortie", length = 30, nullable = false)
    private String typeSortie;

    @Column(name = "prix_cession", precision = 18, scale = 2)
    private BigDecimal prixCession;

    @Column(name = "vnc_cession", precision = 18, scale = 2)
    private BigDecimal vncCession;

    @Column(name = "gain_perte", precision = 18, scale = 2)
    private BigDecimal gainPerte;

    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "document_ref", length = 100)
    private String documentRef;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;
}
