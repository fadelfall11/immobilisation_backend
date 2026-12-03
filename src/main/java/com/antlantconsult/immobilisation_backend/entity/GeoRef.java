package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "geo_ref")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeoRef {

    @Id
    @Column(name = "geo_code", columnDefinition = "NVARCHAR(10)", nullable = false)
    private String geoCode;

    @Column(name = "libelle", nullable = false, length = 200)
    private String libelle;

    @Column(name = "created_at", columnDefinition = "DATETIME2")
    private LocalDateTime createdAt;
}
