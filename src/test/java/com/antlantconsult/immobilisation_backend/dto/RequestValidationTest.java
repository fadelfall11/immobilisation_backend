package com.antlantconsult.immobilisation_backend.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class RequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void fournisseurRequestRejectsMissingNameInvalidEmailAndOversizedPhone() {
        FournisseurCreateRequest request = FournisseurCreateRequest.builder()
                .nom(" ")
                .email("not-an-email")
                .telephone("123456789012345678901")
                .build();

        Set<String> invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertThat(invalidFields).contains("nom", "email", "telephone");
    }

    @Test
    void userRequestRejectsUnknownRole() {
        UtilisateurCreateRequest request = UtilisateurCreateRequest.builder()
                .username("manager")
                .email("manager@example.com")
                .motPasse("motdepasse-securise")
                .nom("Nom")
                .prenom("Prenom")
                .role("SUPERADMIN")
                .build();

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("role"));
    }

    @Test
    void sessionRequestRequiresLabelAndStartDate() {
        SessionInventaireCreateRequest request = SessionInventaireCreateRequest.builder()
                .libelle(" ")
                .locationId(0L)
                .build();

        Set<String> invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertThat(invalidFields).contains("libelle", "dateDebut", "locationId");
    }
}
