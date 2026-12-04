package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "nature_ref")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NatureRef {

    @Id
    @Column(name = "nature_code", columnDefinition = "VARCHAR(2)", nullable = false)
    private String natureCode;

    @Column(name = "libelle", nullable = false, length = 200)
    private String libelle;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;
}
