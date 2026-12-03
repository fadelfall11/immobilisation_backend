package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.AuditLogFilterRequest;
import com.antlantconsult.immobilisation_backend.dto.AuditLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;

import java.util.List;

public interface AuditLogService {
    void logAction(String tableName, String recordId, String action, Integer userId, String details);

    void logAction(String tableName, String recordId, String action, Integer userId, Map<String, ?> details);
    List<AuditLogResponse> getAllAuditLogs(AuditLogFilterRequest filters);
    List<AuditLogResponse> getAuditLogsByUser(Integer userId, AuditLogFilterRequest filters);
    Page<AuditLogResponse> getAuditLogPage(AuditLogFilterRequest filters, Pageable pageable);
    AuditLogResponse getAuditLogById(Long id);
}
