package com.antlantconsult.immobilisation_backend.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

@Configuration
public class JwtConfig {
    /** Longueur minimale de la clé en octets UTF-8 (HS256 exige >= 32). */
    private static final int MIN_SECRET_BYTES = 32;

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration.ms}")
    private long expirationMs;

    /**
     * Validation au démarrage : échoue immédiatement si la clé est absente,
     * trop courte ou si l'expiration est invalide — au lieu d'un
     * WeakKeyException au premier appel JWT.
     */
    @PostConstruct
    void validate() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret est absent ou trop court : fournir une clé d'au moins "
                            + MIN_SECRET_BYTES + " octets via la variable JWT_SECRET.");
        }
        if (expirationMs <= 0) {
            throw new IllegalStateException("jwt.expiration.ms doit être strictement positif.");
        }
    }

    public String getSecret() {
        return secret;
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
