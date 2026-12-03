package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.MouvementResponse;
import com.antlantconsult.immobilisation_backend.dto.PagedResponse;
import com.antlantconsult.immobilisation_backend.service.MouvementService;
import com.antlantconsult.immobilisation_backend.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Mouvements", description = "Historique des transferts et scans")
@SecurityRequirement(name = "bearerAuth")
public class MouvementController {

    private final MouvementService mouvementService;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping("/mouvements")
    @Operation(summary = "Lister tous les mouvements")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<MouvementResponse>>> getAll() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<MouvementResponse> result = mouvementService.getAll();
        auditLogService.logAction("mouvements", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + result.size() + "}");
        return ok("Mouvements récupérés", result);
    }

    @GetMapping("/mouvements/page")
    @Operation(summary = "Lister les mouvements avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<PagedResponse<MouvementResponse>>> getPage(Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<MouvementResponse> page = PagedResponse.from(mouvementService.getPage(pageable));
        auditLogService.logAction("mouvements", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Mouvements récupérés", page);
    }

    @GetMapping("/immobilisations/{id}/mouvements")
    @Operation(summary = "Lister les mouvements d'une immobilisation")
    @PreAuthorize("hasAnyRole('ADMIN','INVENTAIRE','FINANCE')")
    public ResponseEntity<ApiResponse<List<MouvementResponse>>> getByImmobilisation(@PathVariable Long id) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<MouvementResponse> result = mouvementService.getByImmobilisationId(id);
        auditLogService.logAction("mouvements", String.valueOf(id), "READ", userId,
                "{\"action\":\"READ\",\"immobilisationId\":" + id + ",\"count\":" + result.size() + "}");
        return ok("Mouvements récupérés", result);
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
