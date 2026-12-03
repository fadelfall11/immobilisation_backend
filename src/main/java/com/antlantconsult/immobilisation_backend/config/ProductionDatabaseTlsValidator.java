package com.antlantconsult.immobilisation_backend.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionDatabaseTlsValidator {
    private final boolean encryptionEnabled;
    private final boolean trustServerCertificate;

    public ProductionDatabaseTlsValidator(
            @Value("${DB_ENCRYPT:true}") boolean encryptionEnabled,
            @Value("${DB_TRUST_CERT:false}") boolean trustServerCertificate) {
        this.encryptionEnabled = encryptionEnabled;
        this.trustServerCertificate = trustServerCertificate;
    }

    @PostConstruct
    void validate() {
        if (!encryptionEnabled || trustServerCertificate) {
            throw new IllegalStateException(
                    "En production, DB_ENCRYPT doit être true et DB_TRUST_CERT doit être false.");
        }
    }
}
