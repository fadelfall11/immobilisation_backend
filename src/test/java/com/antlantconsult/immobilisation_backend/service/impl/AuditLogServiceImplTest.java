package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.entity.AuditLog;
import com.antlantconsult.immobilisation_backend.repository.AuditLogRepository;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuditLogServiceImplTest {

    @Test
    void logAction_shouldSerializeUserValuesAsValidJson() throws Exception {
        AuditLogRepository logs = mock(AuditLogRepository.class);
        when(logs.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AuditLogServiceImpl service =
                new AuditLogServiceImpl(logs, mock(UtilisateurRepository.class), new ObjectMapper());

        service.logAction("immobilisations", "1", "UPDATE", 7,
                Map.of("libelle", "Matériel \"A\"", "description", "ligne 1\nligne 2"));

        var saved = org.mockito.ArgumentCaptor.forClass(AuditLog.class);
        verify(logs).save(saved.capture());
        JsonNode details = new ObjectMapper().readTree(saved.getValue().getDetails());
        assertThat(details.get("libelle").asText()).isEqualTo("Matériel \"A\"");
        assertThat(details.get("description").asText()).isEqualTo("ligne 1\nligne 2");
    }
}
