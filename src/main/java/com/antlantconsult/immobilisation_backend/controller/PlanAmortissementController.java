package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.service.impl.PlanAmortissementServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/immobilisations/{immobilisationId}/plan-amortissement")
@RequiredArgsConstructor
@Tag(name = "Plan Amortissement", description = "Plans d'amortissement calculés automatiquement")
@SecurityRequirement(name = "bearerAuth")
public class PlanAmortissementController {

    private final PlanAmortissementServiceImpl planService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Récupérer le plan d'amortissement d'une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<PlanAmortissementResponse>>> getPlan(@PathVariable Long immobilisationId) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<PlanAmortissementResponse> result = planService.getPlan(immobilisationId);
        auditLogService.logAction("plan_amortissement", String.valueOf(immobilisationId), "READ", userId,
                "{\"action\":\"READ\",\"immobilisationId\":" + immobilisationId + ",\"count\":" + result.size() + "}");
        return ok("Plan récupéré", result);
    }

    @PostMapping("/recalculer")
    @Operation(summary = "Recalculer le plan d'amortissement")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<ApiResponse<List<PlanAmortissementResponse>>> recalculer(@PathVariable Long immobilisationId) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<PlanAmortissementResponse> result = planService.recalculer(immobilisationId);
        auditLogService.logAction("plan_amortissement", String.valueOf(immobilisationId), "UPDATE", userId,
                "{\"action\":\"UPDATE\",\"type\":\"RECALCUL\",\"immobilisationId\":" + immobilisationId + "}");
        return ok("Plan recalculé", result);
    }

    @PutMapping("/unites-oeuvre")
    @Operation(summary = "Enregistrer les unités d'œuvre réellement consommées pour un exercice")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<ApiResponse<List<PlanAmortissementResponse>>> enregistrerUnitesOeuvre(
            @PathVariable Long immobilisationId,
            @jakarta.validation.Valid @RequestBody UnitesOeuvreRequest request) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<PlanAmortissementResponse> result =
                planService.enregistrerUnitesOeuvre(immobilisationId, request);
        auditLogService.logAction("plan_amortissement", String.valueOf(immobilisationId), "UPDATE", userId,
                "{\"action\":\"UPDATE\",\"type\":\"UNITES_OEUVRE\",\"immobilisationId\":"
                        + immobilisationId + ",\"annee\":" + request.getAnnee() + "}");
        return ok("Unités d'œuvre enregistrées", result);
    }

    @GetMapping("/export-pdf")
    @Operation(summary = "Exporter le plan d'amortissement en PDF")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<byte[]> exportPdf(@PathVariable Long immobilisationId) throws IOException {
        byte[] pdfBytes = planService.generatePdf(immobilisationId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plan-amortissement-" + immobilisationId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
