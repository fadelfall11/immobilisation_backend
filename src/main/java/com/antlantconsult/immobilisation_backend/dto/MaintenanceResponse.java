package com.antlantconsult.immobilisation_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MaintenanceResponse {
    private Long id;
    private Long immobilisationId;
    private String typeMaintenance;
    private LocalDate dateIntervention;
    private BigDecimal cout;
    private String prestataire;
    private String commentaire;
    private LocalDateTime createdAt;
}
