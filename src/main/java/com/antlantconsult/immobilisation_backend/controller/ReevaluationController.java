package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.service.impl.ReevaluationServiceImpl;
import com.antlantconsult.immobilisation_backend.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/reevaluations")
@RequiredArgsConstructor
@Tag(name = "Réévaluations", description = "Gestion des réévaluations d'actifs (IFRS/PCG)")
@SecurityRequirement(name = "bearerAuth")
public class ReevaluationController {

    private final ReevaluationServiceImpl reevaluationService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Lister toutes les réévaluations")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<ReevaluationResponse>>> getAll() {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<ReevaluationResponse> result = reevaluationService.getAll();
        auditLogService.logAction("reevaluations", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + result.size() + "}");
        return ok("Réévaluations récupérées", result);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les réévaluations avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<PagedResponse<ReevaluationResponse>>> getPage(Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<ReevaluationResponse> page = PagedResponse.from(reevaluationService.getPage(pageable));
        auditLogService.logAction("reevaluations", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Réévaluations récupérées", page);
    }

    @GetMapping("/immobilisation/{immoId}")
    @Operation(summary = "Réévaluations par immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<ReevaluationResponse>>> getByImmo(@PathVariable Long immoId) {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<ReevaluationResponse> result = reevaluationService.getByImmobilisation(immoId);
        auditLogService.logAction("reevaluations", String.valueOf(immoId), "READ", userId,
                "{\"action\":\"READ\",\"immobilisationId\":" + immoId + ",\"count\":" + result.size() + "}");
        return ok("Réévaluations récupérées", result);
    }

    @PostMapping
    @Operation(summary = "Créer une réévaluation")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<ApiResponse<ReevaluationResponse>> create(@Valid @RequestBody ReevaluationCreateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ReevaluationResponse data = reevaluationService.creerReevaluation(request, userId);
        auditLogService.logAction("reevaluations", String.valueOf(data.getId()), "CREATE", userId,
                "{\"action\":\"CREATE\",\"recordId\":" + data.getId() + ",\"immobilisationId\":" + request.getImmobilisationId() + "}");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<ReevaluationResponse>builder()
                        .success(true).message("Réévaluation enregistrée")
                        .data(data)
                        .timestamp(LocalDateTime.now()).build());
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
