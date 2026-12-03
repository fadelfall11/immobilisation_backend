package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.dto.PagedResponse;
import com.antlantconsult.immobilisation_backend.entity.Fournisseur;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.FournisseurRepository;
import com.antlantconsult.immobilisation_backend.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/fournisseurs")
@RequiredArgsConstructor
@Tag(name = "Fournisseurs", description = "Gestion des fournisseurs")
@SecurityRequirement(name = "bearerAuth")
public class FournisseurController {

    private final FournisseurRepository fournisseurRepository;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Lister tous les fournisseurs")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<List<FournisseurResponse>>> getAll() {
        Integer userId = SecurityUtils.getCurrentUserId();
        List<FournisseurResponse> list = fournisseurRepository.findAll()
                .stream().map(this::toResponse).collect(Collectors.toList());
        auditLogService.logAction("fournisseurs", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + list.size() + "}");
        return ok("Fournisseurs récupérés", list);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les fournisseurs avec pagination")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<PagedResponse<FournisseurResponse>>> getPage(
            @PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        Integer userId = SecurityUtils.getCurrentUserId();
        PagedResponse<FournisseurResponse> page =
                PagedResponse.from(fournisseurRepository.findAll(pageable).map(this::toResponse));
        auditLogService.logAction("fournisseurs", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Fournisseurs récupérés", page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer un fournisseur")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE','INVENTAIRE')")
    public ResponseEntity<ApiResponse<FournisseurResponse>> getById(@PathVariable Integer id) {
        Integer userId = SecurityUtils.getCurrentUserId();
        Fournisseur f = fournisseurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fournisseur non trouvé: " + id));
        auditLogService.logAction("fournisseurs", String.valueOf(id), "READ", userId,
                "{\"action\":\"READ\",\"recordId\":" + id + "}");
        return ok("Fournisseur récupéré", toResponse(f));
    }

    @PostMapping
    @Operation(summary = "Créer un fournisseur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FournisseurResponse>> create(@Valid @RequestBody FournisseurCreateRequest req) {
        Integer userId = SecurityUtils.getCurrentUserId();
        Fournisseur f = Fournisseur.builder()
                .nom(req.getNom()).adresse(req.getAdresse())
                .email(req.getEmail()).telephone(req.getTelephone())
                .contactName(req.getContactName())
                .createdAt(LocalDateTime.now()).createdBy(userId).build();
        Fournisseur saved = fournisseurRepository.save(f);
        auditLogService.logAction("fournisseurs", String.valueOf(saved.getId()), "CREATE", userId,
                java.util.Map.of("action", "CREATE", "recordId", saved.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<FournisseurResponse>builder()
                        .success(true).message("Fournisseur créé")
                        .data(toResponse(saved))
                        .timestamp(LocalDateTime.now()).build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un fournisseur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Integer id) {
        Integer userId = SecurityUtils.getCurrentUserId();
        if (!fournisseurRepository.existsById(id)) {
            throw new ResourceNotFoundException("Fournisseur non trouvé: " + id);
        }
        fournisseurRepository.deleteById(id);
        auditLogService.logAction("fournisseurs", String.valueOf(id), "DELETE", userId,
                "{\"action\":\"DELETE\",\"recordId\":" + id + "}");
        return ok("Fournisseur supprimé", null);
    }

    private FournisseurResponse toResponse(Fournisseur f) {
        return FournisseurResponse.builder()
                .id(f.getId()).nom(f.getNom()).adresse(f.getAdresse())
                .email(f.getEmail()).telephone(f.getTelephone())
                .contactName(f.getContactName()).createdAt(f.getCreatedAt()).build();
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
