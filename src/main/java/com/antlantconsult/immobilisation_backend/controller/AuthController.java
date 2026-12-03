package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ApiResponse;
import com.antlantconsult.immobilisation_backend.dto.AuthRequest;
import com.antlantconsult.immobilisation_backend.dto.AuthResponse;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.CustomAuthenticationException;
import com.antlantconsult.immobilisation_backend.security.LoginAttemptService;
import com.antlantconsult.immobilisation_backend.service.AuthService;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Endpoints d'authentification")
public class AuthController {
    private final AuthService authService;
    private final AuditLogService auditLogService;
    private final LoginAttemptService loginAttemptService;

    @PostMapping("/login")
    @Operation(summary = "Login utilisateur", description = "Authentifie un utilisateur et retourne un token JWT")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Authentification réussie"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Données invalides"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Credentials invalides")
    })
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody AuthRequest request,
            HttpServletRequest httpRequest) {

        // Rate limiting : 5 échecs / 5 min => blocage 15 min (clé = email + IP)
        String rateLimitKey = request.getEmail().toLowerCase(java.util.Locale.ROOT) + "|" + httpRequest.getRemoteAddr();
        loginAttemptService.assertAllowed(rateLimitKey);

        AuthResponse authResponse;
        try {
            authResponse = authService.login(request);
        } catch (CustomAuthenticationException | BusinessException e) {
            // Échec d'authentification métier : on compte la tentative
            loginAttemptService.onFailure(rateLimitKey);
            throw e;
        }
        loginAttemptService.onSuccess(rateLimitKey);

        auditLogService.logAction("auth", null, "LOGIN", authResponse.getUserId(),
                java.util.Map.of("action", "LOGIN", "userId", authResponse.getUserId()));
        ApiResponse<AuthResponse> response = ApiResponse.<AuthResponse>builder()
                .success(true)
                .message("Authentification réussie")
                .data(authResponse)
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }
}
