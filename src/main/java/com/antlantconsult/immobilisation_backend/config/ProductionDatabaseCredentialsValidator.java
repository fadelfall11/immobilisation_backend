package com.antlantconsult.immobilisation_backend.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionDatabaseCredentialsValidator {
    private final String username;

    public ProductionDatabaseCredentialsValidator(@Value("${DB_USER:}") String username) {
        this.username = username;
    }

    @PostConstruct
    void validate() {
        if (username.isBlank() || "sa".equalsIgnoreCase(username)) {
            throw new IllegalStateException(
                    "En production, DB_USER doit désigner un compte applicatif distinct de SQL Server sa.");
        }
    }
}
