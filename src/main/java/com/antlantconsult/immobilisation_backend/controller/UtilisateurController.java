package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.*;
import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@org.springframework.transaction.annotation.Transactional
@Validated
@RequestMapping("/api/v1/utilisateurs")
@RequiredArgsConstructor
@Tag(name = "Utilisateurs", description = "Administration des utilisateurs")
@SecurityRequirement(name = "bearerAuth")
public class UtilisateurController {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.antlantconsult.immobilisation_backend.service.AuditLogService auditLogService;
    private final com.antlantconsult.immobilisation_backend.security.UserDetailsServiceImpl userDetailsService;

    @PostMapping
    @Operation(summary = "Créer un nouvel utilisateur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> create(
            @Valid @RequestBody UtilisateurCreateRequest request) {
        if (utilisateurRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.badRequest().body(ApiResponse.<UtilisateurResponse>builder()
                    .success(false).message("Le nom d'utilisateur existe déjà").build());
        }
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            return ResponseEntity.badRequest().body(ApiResponse.<UtilisateurResponse>builder()
                    .success(false).message("L'email existe déjà").build());
        }

        Integer currentUserId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = Utilisateur.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .motPasse(passwordEncoder.encode(request.getMotPasse()))
                .nom(request.getNom())
                .prenom(request.getPrenom())
                .role(request.getRole())
                .actif(true)
                .createdAt(LocalDateTime.now())
                .build();
        Utilisateur saved = utilisateurRepository.save(u);
        auditLogService.logAction("utilisateurs", String.valueOf(saved.getId()), "CREATE", currentUserId,
                java.util.Map.of("action", "CREATE", "recordId", saved.getId(), "role", saved.getRole()));
        return ok("Utilisateur créé", toResponse(saved));
    }

    @GetMapping("/me")
    @Operation(summary = "Récupérer mon profil")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> getMyProfile() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé"));
        auditLogService.logAction("utilisateurs", String.valueOf(userId), "READ", userId,
                "{\"action\":\"READ\",\"recordId\":" + userId + "}");
        return ok("Profil récupéré", toResponse(u));
    }

    @PutMapping("/me")
    @Operation(summary = "Modifier mon profil (coordonnées et mot de passe)")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> updateProfile(
            @Valid @RequestBody ProfileUpdateRequest request) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé"));

        String oldNom = u.getNom();
        u.setNom(request.getNom());
        u.setPrenom(request.getPrenom());

        if (request.getNouveauMotPasse() != null && !request.getNouveauMotPasse().isBlank()) {
            if (request.getMotPasseActuel() == null
                    || request.getMotPasseActuel().isBlank()
                    || !passwordEncoder.matches(request.getMotPasseActuel(), u.getMotPasse())) {
                throw new BusinessException("Le mot de passe actuel est incorrect.");
            }
            u.setMotPasse(passwordEncoder.encode(request.getNouveauMotPasse()));
        }

        Utilisateur saved = utilisateurRepository.save(u);
        userDetailsService.invalidateAfterCommit(saved.getEmail());
        auditLogService.logAction("utilisateurs", String.valueOf(userId), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "recordId", userId,
                        "profileChanged", true, "nameChanged", !java.util.Objects.equals(oldNom, saved.getNom())));
        return ok("Profil mis à jour", toResponse(saved));
    }

    @GetMapping
    @Operation(summary = "Lister tous les utilisateurs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<UtilisateurResponse>>> getAll() {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        List<UtilisateurResponse> list = utilisateurRepository.findAll()
                .stream().map(this::toResponse).collect(Collectors.toList());
        auditLogService.logAction("utilisateurs", null, "READ", userId,
                "{\"action\":\"READ\",\"count\":" + list.size() + "}");
        return ok("Utilisateurs récupérés", list);
    }

    @GetMapping("/page")
    @Operation(summary = "Lister les utilisateurs avec pagination")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<UtilisateurResponse>>> getPage(
            @PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        PagedResponse<UtilisateurResponse> page =
                PagedResponse.from(utilisateurRepository.findAll(pageable).map(this::toResponse));
        auditLogService.logAction("utilisateurs", null, "READ", userId,
                "{\"action\":\"READ\",\"page\":" + page.getPage() + ",\"count\":" + page.getContent().size() + "}");
        return ok("Utilisateurs récupérés", page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer un utilisateur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> getById(@PathVariable Integer id) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé: " + id));
        auditLogService.logAction("utilisateurs", String.valueOf(id), "READ", userId,
                "{\"action\":\"READ\",\"recordId\":" + id + "}");
        return ok("Utilisateur récupéré", toResponse(u));
    }

    @PutMapping("/{id}/role")
    @Operation(summary = "Modifier le rôle d'un utilisateur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> updateRole(
            @PathVariable Integer id,
            @RequestParam @Pattern(regexp = "ADMIN|FINANCE|INVENTAIRE", message = "Rôle non autorisé") String role) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé: " + id));
        String oldRole = u.getRole();
        u.setRole(role);
        Utilisateur saved = utilisateurRepository.save(u);
        userDetailsService.invalidateAfterCommit(saved.getEmail());
        auditLogService.logAction("utilisateurs", String.valueOf(id), "UPDATE", userId,
                java.util.Map.of("action", "UPDATE", "recordId", id, "roleChanged",
                        !java.util.Objects.equals(oldRole, role)));
        return ok("Rôle modifié", toResponse(saved));
    }

    @PutMapping("/{id}/actif")
    @Operation(summary = "Activer/désactiver un utilisateur")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UtilisateurResponse>> toggleActif(
            @PathVariable Integer id, @RequestParam @NotNull Boolean actif) {
        Integer userId = com.antlantconsult.immobilisation_backend.util.SecurityUtils.getCurrentUserId();
        Utilisateur u = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur non trouvé: " + id));
        Boolean oldActif = u.getActif();
        u.setActif(actif);
        Utilisateur saved = utilisateurRepository.save(u);
        userDetailsService.invalidateAfterCommit(saved.getEmail());
        auditLogService.logAction("utilisateurs", String.valueOf(id), "UPDATE", userId,
                "{\"action\":\"UPDATE\",\"recordId\":" + id + ",\"oldActif\":" + oldActif + ",\"newActif\":" + actif + "}");
        return ok("Statut modifié", toResponse(saved));
    }

    private UtilisateurResponse toResponse(Utilisateur u) {
        return UtilisateurResponse.builder()
                .id(u.getId()).username(u.getUsername()).nom(u.getNom())
                .prenom(u.getPrenom()).email(u.getEmail()).role(u.getRole())
                .actif(u.getActif()).dernierLogin(u.getDernierLogin())
                .createdAt(u.getCreatedAt()).build();
    }

    private <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .success(true).message(message)
                .data(data).timestamp(LocalDateTime.now()).build());
    }
}
