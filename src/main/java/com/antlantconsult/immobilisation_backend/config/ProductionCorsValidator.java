package com.antlantconsult.immobilisation_backend.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Locale;

@Component
@Profile("prod")
public class ProductionCorsValidator {
    private final List<String> allowedOrigins;

    public ProductionCorsValidator(@Value("${app.cors.allowed-origins:}") List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @PostConstruct
    void validate() {
        if (allowedOrigins.isEmpty()) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS doit contenir au moins une origine de production.");
        }
        for (String origin : allowedOrigins) {
            URI uri;
            try {
                uri = URI.create(origin);
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException("Une origine CORS de production est invalide.", ex);
            }
            String host = uri.getHost();
            if (host == null || "*".equals(origin) || "localhost".equalsIgnoreCase(host)
                    || "127.0.0.1".equals(host) || "::1".equals(host)
                    || !"https".equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException(
                        "En production, chaque origine CORS doit être une URL HTTPS publique explicite.");
            }
        }
    }
}
