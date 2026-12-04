package com.antlantconsult.immobilisation_backend.config;

import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Locale;

@Component
@Profile({"bootstrap-admin", "bootstrap-admin-neon"})
@RequiredArgsConstructor
@Slf4j
public class BootstrapAdminRunner implements ApplicationRunner {
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${BOOTSTRAP_ADMIN_EMAIL:}")
    private String email;

    @Value("${BOOTSTRAP_ADMIN_PASSWORD:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL doit être une adresse e-mail valide.");
        }
        if (password == null || password.length() < 16) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD doit contenir au moins 16 caractères.");
        }
        if (utilisateurRepository.existsByRole("ADMIN")) {
            throw new IllegalStateException(
                    "Un compte administrateur existe déjà; le bootstrap initial est réservé à une base sans administrateur.");
        }
        if (utilisateurRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException("L'adresse de bootstrap existe déjà avec un rôle différent.");
        }

        String username = normalizedEmail.substring(0, normalizedEmail.indexOf('@'));
        if (username.length() > 100 || utilisateurRepository.existsByUsername(username)) {
            throw new IllegalStateException("Le nom d'utilisateur dérivé de l'adresse existe déjà ou est trop long.");
        }

        utilisateurRepository.save(Utilisateur.builder()
                .username(username)
                .email(normalizedEmail)
                .nom("Administrateur")
                .prenom("Initial")
                .motPasse(passwordEncoder.encode(password))
                .role("ADMIN")
                .actif(true)
                .createdAt(LocalDateTime.now())
                .build());
        log.info("Compte administrateur initial créé. Désactivez le profil bootstrap-admin après cette exécution.");
    }
}
