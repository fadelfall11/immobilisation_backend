package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.service.impl.InventaireServiceImpl;
import com.antlantconsult.immobilisation_backend.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/inventaires")
@RequiredArgsConstructor
@Tag(name = "Inventaires", description = "Gestion des sessions d'inventaire physique")
@SecurityRequirement(name = "bearerAuth")
public class InventaireController {

    private final InventaireServiceImpl inventaireService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping("/sessions")
    @Operation(summary = "Lister toutes les sessions d'inventaire")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<SessionInventaireResponse>>> getSessions() {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<SessionInventaireResponse> result = inventaireService.getAllSessions();
        auditLogService.logAction("sessions_inventaire", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + result.size() + "}");
        return ok("Sessions récupérées", result);
    }

    @GetMapping("/sessions/page")
    @Operation(summary = "Lister les sessions d'inventaire avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<PagedResponse<SessionInventaireResponse>>> getSessionsPage(Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<SessionInventaireResponse> page =
                PagedResponse.from(inventaireService.getSessionsPage(pageable));
        auditLogService.logAction("sessions_inventaire", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Sessions récupérées", page);
    }

    @PostMapping("/sessions")
    @Operation(summary = "Créer une nouvelle session d'inventaire")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE')")
    public ResponseEntity<ApiResponse<SessionInventaireResponse>> createSession(
            @Valid @RequestBody SessionInventaireCreateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        SessionInventaireResponse data = inventaireService.creerSession(request, userId);
        auditLogService.logAction("sessions_inventaire", String.valueOf(data.getId()), "CREATE", userId,
                "{\"action\":\"CREATE\",\"recordId\":" + data.getId() + "}");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<SessionInventaireResponse>builder()
                        .success(true).message("Session créée")
                        .data(data)
                        .timestamp(LocalDateTime.now()).build());
    }

    @GetMapping("/sessions/{sessionId}/lignes")
    @Operation(summary = "Lister les lignes d'une session")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<InventaireLigneResponse>>> getLignes(@PathVariable Long sessionId) {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<InventaireLigneResponse> result = inventaireService.getLignes(sessionId);
        auditLogService.logAction("lignes_inventaire", String.valueOf(sessionId), "READ", userId,
                "{\"action\":\"READ\",\"sessionId\":" + sessionId + ",\"count\":" + result.size() + "}");
        return ok("Lignes récupérées", result);
    }

    @PostMapping("/scan")
    @Operation(summary = "Scanner un actif dans une session")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE')")
    public ResponseEntity<ApiResponse<InventaireLigneResponse>> scan(@Valid @RequestBody ScanInventaireRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        InventaireLigneResponse data = inventaireService.scannerActif(request, userId);
        auditLogService.logAction("lignes_inventaire", String.valueOf(data.getId()), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "type", "SCAN",
                        "sessionId", request.getSessionId()));
        return ok("Actif scanné", data);
    }

    @PostMapping("/sessions/{sessionId}/cloturer")
    @Operation(summary = "Clôturer une session d'inventaire")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<ApiResponse<SessionInventaireResponse>> cloturer(@PathVariable Long sessionId) {
        Integer userId = SecurityUtils.getCurrentUserId();
        SessionInventaireResponse data = inventaireService.cloturerSession(sessionId);
        auditLogService.logAction("sessions_inventaire", String.valueOf(sessionId), "UPDATE", userId,
                "{\"action\":\"UPDATE\",\"type\":\"CLOTURER\",\"sessionId\":" + sessionId + "}");
        return ok("Session clôturée", data);
    }

    @GetMapping("/sessions/{sessionId}/export-pdf")
    @Operation(summary = "Exporter un rapport d'inventaire en PDF")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<byte[]> exportInventoryPdf(@PathVariable Long sessionId) throws IOException {
        byte[] pdfBytes = inventaireService.generateInventoryReportPdf(sessionId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inventaire-rapport-" + sessionId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
