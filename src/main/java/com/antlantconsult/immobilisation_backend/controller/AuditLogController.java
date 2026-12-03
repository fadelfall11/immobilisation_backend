package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.AuditLogFilterRequest;
import com.antlantconsult.immobilisation_backend.dto.AuditLogResponse;
import com.antlantconsult.immobilisation_backend.dto.PagedResponse;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Audit Logs", description = "Journal d'audit des actions utilisateur")
@SecurityRequirement(name = "bearerAuth")
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Lister tous les logs d'audit avec filtres")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getAll(
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        AuditLogFilterRequest filters = AuditLogFilterRequest.builder()
                .userId(userId)
                .action(action)
                .tableName(tableName)
                .startDate(startDate)
                .endDate(endDate)
                .build();
        
        List<AuditLogResponse> logs = auditLogService.getAllAuditLogs(filters);
        return ok("Logs d'audit récupérés", logs);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les logs d'audit avec pagination")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<AuditLogResponse>>> getPage(
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(sort = {"changedAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        AuditLogFilterRequest filters = AuditLogFilterRequest.builder()
                .userId(userId).action(action).tableName(tableName)
                .startDate(startDate).endDate(endDate).build();
        return ok("Logs d'audit récupérés", PagedResponse.from(
                auditLogService.getAuditLogPage(filters, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer un log d'audit par ID")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AuditLogResponse>> getById(@PathVariable Long id) {
        AuditLogResponse log = auditLogService.getAuditLogById(id);
        return ok("Log d'audit récupéré", log);
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Lister les logs d'un utilisateur spécifique")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getByUser(
            @PathVariable Integer userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        AuditLogFilterRequest filters = AuditLogFilterRequest.builder()
                .userId(userId)
                .action(action)
                .tableName(tableName)
                .startDate(startDate)
                .endDate(endDate)
                .build();
        
        List<AuditLogResponse> logs = auditLogService.getAuditLogsByUser(userId, filters);
        return ok("Logs d'audit de l'utilisateur récupérés", logs);
    }

    @GetMapping("/user/{userId}/page")
    @Operation(summary = "Lister les logs d'un utilisateur avec pagination")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<AuditLogResponse>>> getByUserPage(
            @PathVariable Integer userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(sort = {"changedAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        AuditLogFilterRequest filters = AuditLogFilterRequest.builder()
                .userId(userId).action(action).tableName(tableName)
                .startDate(startDate).endDate(endDate).build();
        return ok("Logs d'audit de l'utilisateur récupérés", PagedResponse.from(
                auditLogService.getAuditLogPage(filters, pageable)));
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
