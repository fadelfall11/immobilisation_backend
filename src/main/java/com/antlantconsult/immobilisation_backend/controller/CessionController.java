package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.service.impl.CessionServiceImpl;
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
@RequestMapping("/api/v1/cessions")
@RequiredArgsConstructor
@Tag(name = "Cessions", description = "Gestion des sorties/cessions d'actifs")
@SecurityRequirement(name = "bearerAuth")
public class CessionController {

    private final CessionServiceImpl cessionService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Lister toutes les cessions")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<CessionResponse>>> getAll() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<CessionResponse> result = cessionService.getAll();
        auditLogService.logAction("cessions", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + result.size() + "}");
        return ok("Cessions récupérées", result);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les cessions avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<PagedResponse<CessionResponse>>> getPage(Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<CessionResponse> page = PagedResponse.from(cessionService.getPage(pageable));
        auditLogService.logAction("cessions", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Cessions récupérées", page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer une cession par ID")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<CessionResponse>> getById(@PathVariable Long id) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        CessionResponse result = cessionService.getById(id);
        auditLogService.logAction("cessions", String.valueOf(id), "READ", userId,
                "{\"action\":\"READ\",\"recordId\":" + id + "}");
        return ok("Cession récupérée", result);
    }

    @PostMapping
    @Operation(summary = "Créer une cession (sortie d'actif)")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<ApiResponse<CessionResponse>> create(@Valid @RequestBody CessionCreateRequest request) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        CessionResponse data = cessionService.creerCession(request, userId);
        auditLogService.logAction("cessions", String.valueOf(data.getId()), "CREATE", userId,
                "{\"action\":\"CREATE\",\"recordId\":" + data.getId() + ",\"immobilisationId\":" + request.getImmobilisationId() + "}");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<CessionResponse>builder()
                        .success(true).message("Cession enregistrée")
                        .data(data).timestamp(LocalDateTime.now()).build());
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
