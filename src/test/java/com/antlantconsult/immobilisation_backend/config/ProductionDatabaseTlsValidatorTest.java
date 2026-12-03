package com.antlantconsult.immobilisation_backend.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionDatabaseTlsValidatorTest {
    @Test
    void acceptsEncryptedConnectionWithCertificateValidation() {
        ProductionDatabaseTlsValidator validator = new ProductionDatabaseTlsValidator(true, false);

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsUnencryptedOrUntrustedProductionConnections() {
        assertThatThrownBy(() -> new ProductionDatabaseTlsValidator(false, false).validate())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionDatabaseTlsValidator(true, true).validate())
                .isInstanceOf(IllegalStateException.class);
    }
}
