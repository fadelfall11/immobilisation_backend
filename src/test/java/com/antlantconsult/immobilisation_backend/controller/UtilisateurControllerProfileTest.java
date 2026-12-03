package com.antlantconsult.immobilisation_backend.controller;

import com.antlantconsult.immobilisation_backend.dto.ProfileUpdateRequest;
import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import com.antlantconsult.immobilisation_backend.security.UserDetailsServiceImpl;
import com.antlantconsult.immobilisation_backend.security.UserPrincipal;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UtilisateurControllerProfileTest {

    private final UtilisateurRepository repository = mock(UtilisateurRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private final UserDetailsServiceImpl userDetailsService =
            new UserDetailsServiceImpl(repository);
    private final UtilisateurController controller =
            new UtilisateurController(repository, passwordEncoder, auditLogService, userDetailsService);

    private final Utilisateur utilisateur = Utilisateur.builder()
            .id(7)
            .username("admin")
            .email("admin@example.com")
            .nom("Admin")
            .prenom("Compte")
            .motPasse("encoded-current-password")
            .role("ADMIN")
            .actif(true)
            .build();

    @BeforeEach
    void authenticateCurrentUser() {
        UserPrincipal principal = new UserPrincipal(7, utilisateur.getEmail(),
                utilisateur.getMotPasse(), java.util.List.of(), true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, principal.getPassword(), principal.getAuthorities()));
        when(repository.findById(7)).thenReturn(Optional.of(utilisateur));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void passwordChangeRequiresTheCurrentPassword() {
        when(passwordEncoder.matches("incorrect", utilisateur.getMotPasse())).thenReturn(false);
        ProfileUpdateRequest request = ProfileUpdateRequest.builder()
                .nom("Admin")
                .prenom("Compte")
                .motPasseActuel("incorrect")
                .nouveauMotPasse("new-secure-password")
                .build();

        assertThatThrownBy(() -> controller.updateProfile(request))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Le mot de passe actuel est incorrect.");

        verify(repository, never()).save(any(Utilisateur.class));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void passwordChangeEncodesTheNewPasswordAfterCheckingTheCurrentOne() {
        when(passwordEncoder.matches("current-password", utilisateur.getMotPasse())).thenReturn(true);
        when(passwordEncoder.encode("new-secure-password")).thenReturn("encoded-new-password");
        when(repository.save(any(Utilisateur.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ProfileUpdateRequest request = ProfileUpdateRequest.builder()
                .nom("Admin")
                .prenom("Compte")
                .motPasseActuel("current-password")
                .nouveauMotPasse("new-secure-password")
                .build();

        controller.updateProfile(request);

        assertThat(utilisateur.getMotPasse()).isEqualTo("encoded-new-password");
        verify(passwordEncoder).matches("current-password", "encoded-current-password");
        verify(passwordEncoder).encode("new-secure-password");
        verify(repository).save(utilisateur);
    }
}
