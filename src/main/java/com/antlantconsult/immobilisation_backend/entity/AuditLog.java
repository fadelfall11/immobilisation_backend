package com.antlantconsult.immobilisation_backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_name", length = 128)
    private String tableName;

    @Column(name = "record_id", length = 128)
    private String recordId;

    @Column(name = "action", length = 50)
    private String action;

    @Column(name = "changed_by")
    private Integer changedBy;

    @Column(name = "changed_at", columnDefinition = "DATETIME2")
    private LocalDateTime changedAt;

    @Column(name = "details", columnDefinition = "NVARCHAR(MAX)")
    private String details;
}
