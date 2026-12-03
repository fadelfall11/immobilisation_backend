package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.service.AssetLocationService;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import com.antlantconsult.immobilisation_backend.util.SecurityUtils;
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
@RequestMapping("/api/v1/localisations")
@RequiredArgsConstructor
@Tag(name = "Localisations", description = "Gestion hiérarchique des localisations")
@SecurityRequirement(name = "bearerAuth")
public class AssetLocationController {

    private final AssetLocationService assetLocationService;
    private final AuditLogService auditLogService;

    @GetMapping("/tree")
    @Operation(summary = "Arborescence des localisations")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<AssetLocationResponse>>> getTree() {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<AssetLocationResponse> result = assetLocationService.getTree();
        auditLogService.logAction("asset_locations", null, "READ", userId,
                "{\"action\":\"READ\",\"scope\":\"TREE\",\"count\":" + result.size() + "}");
        return ok("Arborescence des localisations récupérée", result);
    }

    @GetMapping("/search")
    @Operation(summary = "Rechercher des localisations")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<AssetLocationResponse>>> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String locationType,
            @RequestParam(required = false) Long parentId
    ) {
        return ok("Localisations récupérées", assetLocationService.search(query, locationType, parentId));
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Indicateurs par localisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<LocationDashboardResponse>> dashboard() {
        return ok("Indicateurs de localisation récupérés", assetLocationService.getDashboard());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une localisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<AssetLocationResponse>> getById(@PathVariable Long id) {
        return ok("Localisation récupérée", assetLocationService.getById(id));
    }

    @GetMapping("/{id}/immobilisations")
    @Operation(summary = "Lister les immobilisations d'une localisation et de ses descendants")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<ImmobilisationListResponse>>> getImmobilisations(
            @PathVariable Long id,
            @RequestParam(required = false) String etat,
            @RequestParam(required = false) String search
    ) {
        return ok("Immobilisations récupérées", assetLocationService.getImmobilisations(id, etat, search));
    }

    @PostMapping
    @Operation(summary = "Créer une localisation")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AssetLocationResponse>> create(@Valid @RequestBody AssetLocationCreateRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId();
        AssetLocationResponse data = assetLocationService.create(request, userId);
        auditLogService.logAction("asset_locations", String.valueOf(data.getId()), "CREATE", userId,
                java.util.Map.of("action", "CREATE", "recordId", data.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<AssetLocationResponse>builder()
                        .success(true)
                        .message("Localisation créée")
                        .data(data)
                        .timestamp(LocalDateTime.now())
                        .build());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une localisation")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AssetLocationResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody AssetLocationCreateRequest request
    ) {
        Integer userId = SecurityUtils.getCurrentUserId();
        AssetLocationResponse data = assetLocationService.update(id, request, userId);
        auditLogService.logAction("asset_locations", String.valueOf(id), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "recordId", id));
        return ok("Localisation modifiée", data);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une localisation")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
        Integer userId = SecurityUtils.getCurrentUserId();
        assetLocationService.delete(id, userId);
        auditLogService.logAction("asset_locations", String.valueOf(id), "DELETE", userId,
                "{\"action\":\"DELETE\",\"recordId\":" + id + "}");
        return ok("Localisation supprimée", null);
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .timestamp(LocalDateTime.now())
                .build());
    }
}
