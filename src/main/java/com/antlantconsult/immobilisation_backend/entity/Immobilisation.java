package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entité Immobilisation.
 * Les codes geo/analytic/nature sont des CHAR dans la base ;
 * on les stocke en String ET on déclare les @ManyToOne read-only
 * (insertable=false, updatable=false) pour pouvoir mapper les libellés
 * via MapStruct sans requête supplémentaire.
 */
@Entity
@Table(name = "immobilisations")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Immobilisation {

    // ── PK ────────────────────────────────────────────────────────────────────
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ── Code composite ────────────────────────────────────────────────────────
    @Column(name = "code_full", columnDefinition = "NVARCHAR(17)", nullable = false, unique = true)
    private String codeFull;

    @Column(name = "geo_code", columnDefinition = "NVARCHAR(10)", nullable = false)
    private String geoCode;

    @Column(name = "analytic_code", columnDefinition = "CHAR(2)", nullable = false)
    private String analyticCode;

    @Column(name = "nature_code", columnDefinition = "CHAR(2)", nullable = false)
    private String natureCode;

    @Column(name = "sequence_code", columnDefinition = "CHAR(3)", nullable = false)
    private String sequenceCode;

    // ── Relations read-only (pour libellés via MapStruct) ─────────────────────
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "geo_code", referencedColumnName = "geo_code",
                insertable = false, updatable = false)
    private GeoRef geoRef;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analytic_code", referencedColumnName = "analytic_code",
                insertable = false, updatable = false)
    private AnalyticRef analyticRef;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nature_code", referencedColumnName = "nature_code",
                insertable = false, updatable = false)
    private NatureRef natureRef;

    // ── Barcode et géo courante ───────────────────────────────────────────────
    @Column(name = "barcode_value", length = 50, unique = true)
    private String barcodeValue;

    @Column(name = "current_geo_code", columnDefinition = "NVARCHAR(10)")
    private String currentGeoCode;

    @Column(name = "location_id")
    private Long locationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id", insertable = false, updatable = false)
    private AssetLocation location;

    // ── Descriptif ────────────────────────────────────────────────────────────
    @Column(name = "libelle", length = 255)
    private String libelle;

    @Column(name = "etat", length = 50)
    @Builder.Default
    private String etat = "EN_SERVICE";

    @Column(name = "description", columnDefinition = "NVARCHAR(MAX)")
    private String description;

    // ── Financier ─────────────────────────────────────────────────────────────
    @Column(name = "date_acquisition")
    private LocalDate dateAcquisition;

    @Column(name = "valeur", precision = 18, scale = 2)
    private BigDecimal valeur;

    @Column(name = "taux_amortissement", precision = 5, scale = 2)
    private BigDecimal tauxAmortissement;

    @Column(name = "methode_amortissement", length = 20)
    private String methodeAmortissement;

    @Column(name = "total_unites_oeuvre")
    private Long totalUnitesOeuvre;

    // ── Fournisseur (FK réelle : fournisseur_id INT) ─────────────────────────
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fournisseur_id")
    private Fournisseur fournisseur;

    // ── Audit ─────────────────────────────────────────────────────────────────
    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;

    @Column(name = "updated_by")
    private Integer updatedBy;

    @Column(name = "updated_at", columnDefinition = "DATETIME2")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at", columnDefinition = "DATETIME2")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private Integer deletedBy;
}
