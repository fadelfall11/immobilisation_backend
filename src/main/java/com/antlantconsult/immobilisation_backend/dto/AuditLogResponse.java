package com.antlantconsult.immobilisation_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogResponse {
    private Long id;
    private String tableName;
    private String recordId;
    private String action;
    private Integer changedBy;
    private String changedByUsername;
    private String changedByFullName;
    private LocalDateTime changedAt;
    private String details;
}
