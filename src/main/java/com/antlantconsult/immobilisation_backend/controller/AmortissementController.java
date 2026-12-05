package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.AmortissementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.AmortissementResponse;
import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.service.AmortissementService;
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
@RequestMapping("/api/v1/amortissements")
@RequiredArgsConstructor
@Tag(name = "Amortissements", description = "Gestion des amortissements")
@SecurityRequirement(name = "bearerAuth")
public class AmortissementController {
    private final AmortissementService amortissementService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping("/immobilisations/{immobilisationId}")
    @Operation(summary = "Lister les amortissements", description = "Retourne les amortissements d'une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    public ResponseEntity<ApiResponse<List<AmortissementResponse>>> getByImmobilisationId(
            @PathVariable Long immobilisationId) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<AmortissementResponse> data = amortissementService.getByImmobilisationId(immobilisationId);
        auditLogService.logAction("amortissements", null, "READ", userId,
                "{\"action\":\"READ\",\"immobilisationId\":" + immobilisationId + ",\"count\":" + data.size() + "}");
        ApiResponse<List<AmortissementResponse>> response = ApiResponse.<List<AmortissementResponse>>builder()
                .success(true)
                .message("Amortissements récupérés")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @Operation(summary = "Créer un amortissement", description = "Crée un nouvel amortissement")
    @PreAuthorize("hasAnyRole('ADMIN', 'FINANCE')")
    public ResponseEntity<ApiResponse<AmortissementResponse>> create(
            @Valid @RequestBody AmortissementCreateRequest request) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        AmortissementResponse data = amortissementService.createAmortissement(request, userId);
        auditLogService.logAction("amortissements", String.valueOf(data.getId()), "CREATE", userId,
                "{\"action\":\"CREATE\",\"recordId\":" + data.getId() + ",\"immobilisationId\":" + request.getImmobilisationId() + ",\"montantAmorti\":" + request.getMontantAmorti() + "}");
        ApiResponse<AmortissementResponse> response = ApiResponse.<AmortissementResponse>builder()
                .success(true)
                .message("Amortissement créé")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
