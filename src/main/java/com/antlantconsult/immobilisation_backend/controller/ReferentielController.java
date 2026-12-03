package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.AnalyticRefResponse;
import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.GeoRefResponse;
import com.antlantconsult.immobilisation_backend.dto.NatureRefResponse;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import com.antlantconsult.immobilisation_backend.service.ReferentielService;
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
@RequestMapping("/api/v1/referentiels")
@RequiredArgsConstructor
@Tag(name = "Référentiels", description = "Gestion des référentiels (géo, analytique, nature)")
@SecurityRequirement(name = "bearerAuth")
public class ReferentielController {
    private final ReferentielService referentielService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping("/geo")
    @Operation(summary = "Lister les référentiels géo", description = "Retourne la liste des référentiels géographiques")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<GeoRefResponse>>> getAllGeoRefs() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<GeoRefResponse> data = referentielService.getAllGeoRefs();
        auditLogService.logAction("geo_refs", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + data.size() + "}");
        ApiResponse<List<GeoRefResponse>> response = ApiResponse.<List<GeoRefResponse>>builder()
                .success(true)
                .message("Référentiels géo récupérés")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @PostMapping("/geo")
    @Operation(summary = "Créer un référentiel géo", description = "Crée un nouveau référentiel géographique")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<GeoRef>> createGeoRef(@Valid @RequestBody GeoRef geoRef) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        GeoRef data = referentielService.createGeoRef(geoRef, userId);
        auditLogService.logAction("geo_refs", data.getGeoCode(), "CREATE", userId,
                java.util.Map.of("action", "CREATE"));
        ApiResponse<GeoRef> response = ApiResponse.<GeoRef>builder()
                .success(true)
                .message("Référentiel géo créé")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/geo/{geoCode}")
    @Operation(summary = "Supprimer un référentiel géo", description = "Supprime un référentiel géographique")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> deleteGeoRef(@PathVariable String geoCode) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        referentielService.deleteGeoRef(geoCode);
        auditLogService.logAction("geo_refs", geoCode, "DELETE", userId,
                java.util.Map.of("action", "DELETE"));
        ApiResponse<Object> response = ApiResponse.builder()
                .success(true)
                .message("Référentiel géo supprimé")
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analytic")
    @Operation(summary = "Lister les référentiels analytiques", description = "Retourne la liste des référentiels analytiques")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<AnalyticRefResponse>>> getAllAnalyticRefs() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<AnalyticRefResponse> data = referentielService.getAllAnalyticRefs();
        auditLogService.logAction("analytic_refs", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + data.size() + "}");
        ApiResponse<List<AnalyticRefResponse>> response = ApiResponse.<List<AnalyticRefResponse>>builder()
                .success(true)
                .message("Référentiels analytiques récupérés")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @PostMapping("/analytic")
    @Operation(summary = "Créer un référentiel analytique", description = "Crée un nouveau référentiel analytique")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticRef>> createAnalyticRef(@Valid @RequestBody AnalyticRef analyticRef) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        AnalyticRef data = referentielService.createAnalyticRef(analyticRef, userId);
        auditLogService.logAction("analytic_refs", data.getAnalyticCode(), "CREATE", userId,
                java.util.Map.of("action", "CREATE"));
        ApiResponse<AnalyticRef> response = ApiResponse.<AnalyticRef>builder()
                .success(true)
                .message("Référentiel analytique créé")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/analytic/{analyticCode}")
    @Operation(summary = "Supprimer un référentiel analytique", description = "Supprime un référentiel analytique")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> deleteAnalyticRef(@PathVariable String analyticCode) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        referentielService.deleteAnalyticRef(analyticCode);
        auditLogService.logAction("analytic_refs", analyticCode, "DELETE", userId,
                java.util.Map.of("action", "DELETE"));
        ApiResponse<Object> response = ApiResponse.builder()
                .success(true)
                .message("Référentiel analytique supprimé")
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/nature")
    @Operation(summary = "Lister les référentiels nature", description = "Retourne la liste des référentiels nature")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<NatureRefResponse>>> getAllNatureRefs() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<NatureRefResponse> data = referentielService.getAllNatureRefs();
        auditLogService.logAction("nature_refs", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + data.size() + "}");
        ApiResponse<List<NatureRefResponse>> response = ApiResponse.<List<NatureRefResponse>>builder()
                .success(true)
                .message("Référentiels nature récupérés")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }

    @PostMapping("/nature")
    @Operation(summary = "Créer un référentiel nature", description = "Crée un nouveau référentiel nature")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<NatureRef>> createNatureRef(@Valid @RequestBody NatureRef natureRef) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        NatureRef data = referentielService.createNatureRef(natureRef, userId);
        auditLogService.logAction("nature_refs", data.getNatureCode(), "CREATE", userId,
                java.util.Map.of("action", "CREATE"));
        ApiResponse<NatureRef> response = ApiResponse.<NatureRef>builder()
                .success(true)
                .message("Référentiel nature créé")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/nature/{natureCode}")
    @Operation(summary = "Supprimer un référentiel nature", description = "Supprime un référentiel nature")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> deleteNatureRef(@PathVariable String natureCode) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        referentielService.deleteNatureRef(natureCode);
        auditLogService.logAction("nature_refs", natureCode, "DELETE", userId,
                java.util.Map.of("action", "DELETE"));
        ApiResponse<Object> response = ApiResponse.builder()
                .success(true)
                .message("Référentiel nature supprimé")
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }
}
