package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {
    List<AuditLog> findByChangedBy(Integer userId);
    List<AuditLog> findByChangedAtBetween(LocalDateTime start, LocalDateTime end);
    List<AuditLog> findByAction(String action);
    List<AuditLog> findByTableName(String tableName);
    List<AuditLog> findByChangedByAndAction(Integer userId, String action);
    List<AuditLog> findByChangedByAndTableName(Integer userId, String tableName);
    List<AuditLog> findByActionAndTableName(String action, String tableName);
}
