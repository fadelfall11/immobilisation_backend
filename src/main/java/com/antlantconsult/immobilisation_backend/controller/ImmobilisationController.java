package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationEtatUpdateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationListResponse;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationResponse;
import com.antlantconsult.immobilisation_backend.dto.PagedResponse;
import com.antlantconsult.immobilisation_backend.dto.ScanRequest;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import com.antlantconsult.immobilisation_backend.service.ImmobilisationService;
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/immobilisations")
@RequiredArgsConstructor
@Tag(name = "Immobilisations", description = "Gestion des immobilisations")
@SecurityRequirement(name = "bearerAuth")
public class ImmobilisationController {

    private final ImmobilisationService immobilisationService;
    private final AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Lister les immobilisations actives")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<ImmobilisationListResponse>>> getAll() {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<ImmobilisationListResponse> result = immobilisationService.getAll();
        auditLogService.logAction("immobilisations", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + result.size() + "}");
        return ok("Immobilisations recuperees", result);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les immobilisations avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<PagedResponse<ImmobilisationListResponse>>> getPage(Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<ImmobilisationListResponse> page =
                PagedResponse.from(immobilisationService.getPage(pageable));
        auditLogService.logAction("immobilisations", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Immobilisations récupérées", page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Recuperer une immobilisation par ID")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> getById(@PathVariable Long id) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.getById(id);
        auditLogService.logAction("immobilisations", String.valueOf(id), "READ", userId,
                "{\"action\":\"READ\",\"recordId\":" + id + "}");
        return ok("Immobilisation recuperee", result);
    }

    @GetMapping("/code/{codeFull}")
    @Operation(summary = "Rechercher par code complet")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> getByCodeFull(@PathVariable String codeFull) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.getByCodeFull(codeFull);
        auditLogService.logAction("immobilisations", codeFull, "READ", userId,
                java.util.Map.of("action", "READ"));
        return ok("Immobilisation recuperee", result);
    }

    @GetMapping("/barcode/{barcodeValue}")
    @Operation(summary = "Rechercher par code-barre")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> getByBarcode(@PathVariable String barcodeValue) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.getByBarcode(barcodeValue);
        auditLogService.logAction("immobilisations", barcodeValue, "READ", userId,
                java.util.Map.of("action", "READ"));
        return ok("Immobilisation recuperee", result);
    }

    @GetMapping("/geo/{geoCode}")
    @Operation(summary = "Lister par localisation geographique")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<ImmobilisationListResponse>>> getByGeoCode(@PathVariable String geoCode) {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<ImmobilisationListResponse> result = immobilisationService.getByGeoCode(geoCode);
        auditLogService.logAction("immobilisations", geoCode, "READ", userId,
                java.util.Map.of("action", "READ", "count", result.size()));
        return ok("Immobilisations recuperees", result);
    }

    @GetMapping("/geo/{geoCode}/page")
    @Operation(summary = "Lister les immobilisations d'une localisation avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<PagedResponse<ImmobilisationListResponse>>> getByGeoCodePage(
            @PathVariable String geoCode, Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<ImmobilisationListResponse> page =
                PagedResponse.from(immobilisationService.getPageByGeoCode(geoCode, pageable));
        auditLogService.logAction("immobilisations", geoCode, "READ", userId,
                java.util.Map.of("action", "READ", "page", page.getPage(),
                        "count", page.getContent().size()));
        return ok("Immobilisations récupérées", page);
    }

    @PostMapping
    @Operation(summary = "Creer une immobilisation (via sp_create_immobilisation)")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> create(
            @Valid @RequestBody ImmobilisationCreateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse data = immobilisationService.createImmobilisation(request, userId);
        auditLogService.logAction("immobilisations", String.valueOf(data.getId()), "CREATE", userId,
                java.util.Map.of("action", "CREATE", "recordId", data.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<ImmobilisationResponse>builder()
                        .success(true).message("Immobilisation creee")
                        .data(data).timestamp(LocalDateTime.now()).build());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une immobilisation")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody ImmobilisationCreateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse data = immobilisationService.updateImmobilisation(id, request, userId);
        auditLogService.logAction("immobilisations", String.valueOf(id), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "recordId", id));
        return ok("Immobilisation modifiée", data);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une immobilisation (soft delete via sp_delete_immobilisation)")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
        Integer userId = SecurityUtils.getCurrentUserId();
        immobilisationService.deleteImmobilisation(id, userId);
        auditLogService.logAction("immobilisations", String.valueOf(id), "DELETE", userId,
                "{\"action\":\"DELETE\",\"recordId\":" + id + "}");
        return ok("Immobilisation supprimee", null);
    }

    @PutMapping("/{id}/etat")
    @Operation(summary = "Mettre à jour rapidement l'état d'une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> updateEtat(
            @PathVariable Long id,
            @Valid @RequestBody ImmobilisationEtatUpdateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.updateEtat(id, request, userId);
        auditLogService.logAction("immobilisations", String.valueOf(id), "UPDATE", userId,
                "{\"action\":\"UPDATE\",\"type\":\"STATE\",\"recordId\":" + id + ",\"etat\":\"" + result.getEtat() + "\"}");
        return ok("Etat de l'immobilisation mis a jour", result);
    }

    @PostMapping("/{id}/transferer")
    @Operation(summary = "Transferer une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> transferer(
            @PathVariable Long id,
            @RequestParam String geoDestination) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.transferer(id, geoDestination, userId);
        auditLogService.logAction("immobilisations", String.valueOf(id), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "type", "TRANSFER", "recordId", id));
        return ok("Immobilisation transferee", result);
    }

    @PostMapping("/scan")
    @Operation(summary = "Scanner une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE')")
    public ResponseEntity<ApiResponse<ImmobilisationResponse>> scanner(
            @Valid @RequestBody ScanRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        ImmobilisationResponse result = immobilisationService.scanner(
                request.getBarcodeValue(),
                request.getNouveauGeoCode(),
                userId
        );
        auditLogService.logAction("immobilisations", request.getBarcodeValue(), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "type", "SCAN"));
        return ok("Immobilisation scannee", result);
    }

    @GetMapping("/export-pdf")
    @Operation(summary = "Exporter le rapport des immobilisations en PDF")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<StreamingResponseBody> exportImmobilisationsPdf() {
        StreamingResponseBody responseBody = immobilisationService::writeImmobilisationsReportPdf;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"immobilisations-rapport-" + System.currentTimeMillis() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(responseBody);
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
