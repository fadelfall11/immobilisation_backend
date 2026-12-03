package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.MaintenanceCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MaintenanceResponse;
import com.antlantconsult.immobilisation_backend.service.MaintenanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/maintenances")
@RequiredArgsConstructor
@Tag(name = "Maintenances", description = "Gestion des maintenances d'immobilisations")
@SecurityRequirement(name = "bearerAuth")
public class MaintenanceController {
    private final MaintenanceService maintenanceService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping("/immobilisations/{immobilisationId}")
    @Operation(summary = "Lister les maintenances", description = "Retourne les maintenances d'une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    public ResponseEntity<ApiResponse<List<MaintenanceResponse>>> getByImmobilisationId(
            @PathVariable Long immobilisationId) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<MaintenanceResponse> data = maintenanceService.getByImmobilisationId(immobilisationId);
        auditLogService.logAction("maintenances", null, "READ", userId,
                "{\"action\":\"READ\",\"immobilisationId\":" + immobilisationId + ",\"count\":" + data.size() + "}");
        ApiResponse<List<MaintenanceResponse>> response = ApiResponse.<List<MaintenanceResponse>>builder()
                .success(true)
                .message("Maintenances récupérées")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @Operation(summary = "Créer une maintenance", description = "Crée une nouvelle maintenance")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    public ResponseEntity<ApiResponse<MaintenanceResponse>> create(
            @Valid @RequestBody MaintenanceCreateRequest request) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        MaintenanceResponse data = maintenanceService.createMaintenance(request, userId);
        auditLogService.logAction("maintenances", String.valueOf(data.getId()), "CREATE", userId,
                "{\"action\":\"CREATE\",\"recordId\":" + data.getId() + ",\"immobilisationId\":" + request.getImmobilisationId() + ",\"dateIntervention\":\"" + request.getDateIntervention() + "\"}");
        ApiResponse<MaintenanceResponse> response = ApiResponse.<MaintenanceResponse>builder()
                .success(true)
                .message("Maintenance créée")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
