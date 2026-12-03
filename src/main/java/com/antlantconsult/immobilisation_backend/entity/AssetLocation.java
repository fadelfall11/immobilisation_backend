package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "asset_locations")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", length = 50, nullable = false, unique = true)
    private String code;

    @Column(name = "label", length = 160, nullable = false)
    private String label;

    @Column(name = "location_type", length = 20, nullable = false)
    private String locationType;

    @Column(name = "parent_id")
    private Long parentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private AssetLocation parent;

    @Column(name = "geo_code", columnDefinition = "NVARCHAR(10)", nullable = false)
    private String geoCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "geo_code", referencedColumnName = "geo_code", insertable = false, updatable = false)
    private GeoRef geoRef;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "created_at", columnDefinition = "DATETIME2", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_by")
    private Integer updatedBy;

    @Column(name = "updated_at", columnDefinition = "DATETIME2")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_by")
    private Integer deletedBy;

    @Column(name = "deleted_at", columnDefinition = "DATETIME2")
    private LocalDateTime deletedAt;
}
