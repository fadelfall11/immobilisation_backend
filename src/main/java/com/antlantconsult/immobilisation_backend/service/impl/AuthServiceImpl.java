package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.AuthRequest;
import com.antlantconsult.immobilisation_backend.dto.AuthResponse;
import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.CustomAuthenticationException;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import com.antlantconsult.immobilisation_backend.security.JwtUtil;
import com.antlantconsult.immobilisation_backend.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    public AuthResponse login(AuthRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getMotPasse()
                    )
            );

            String token = jwtUtil.generateToken(authentication);
            Utilisateur utilisateur = utilisateurRepository.findByEmailAndActifTrue(request.getEmail())
                    .orElseThrow(() -> new BusinessException("Utilisateur non trouvé"));

            utilisateur.setDernierLogin(LocalDateTime.now());
            utilisateurRepository.save(utilisateur);

            return AuthResponse.builder()
                    .token(token)
                    .type("Bearer")
                    .expiresIn(jwtUtil.getExpirationTime())
                    .userId(utilisateur.getId())
                    .nom(utilisateur.getNom())
                    .prenom(utilisateur.getPrenom())
                    .email(utilisateur.getEmail())
                    .role(utilisateur.getRole())
                    .build();
        } catch (AuthenticationException e) {
            log.warn("Authentification échouée");
            throw new CustomAuthenticationException("Email ou mot de passe invalide");
        }
    }
}
