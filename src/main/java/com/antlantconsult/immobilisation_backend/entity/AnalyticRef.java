package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analytic_ref")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticRef {

    @Id
    @Column(name = "analytic_code", columnDefinition = "VARCHAR(2)", nullable = false)
    private String analyticCode;

    @Column(name = "libelle", nullable = false, length = 200)
    private String libelle;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
