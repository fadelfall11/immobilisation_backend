package com.antlantconsult.immobilisation_backend.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@Slf4j
public class DbSessionContextHelper {
    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public void setUserId(Integer userId) {
        if (userId == null) {
            return;
        }
        entityManager.createNativeQuery("EXEC sp_set_session_context N'user_id', :userId")
                .setParameter("userId", userId)
                .executeUpdate();

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    clearUserIdSafely();
                }
            });
        }
    }

    public void clearUserIdSafely() {
        try {
            entityManager.createNativeQuery("EXEC sp_set_session_context N'user_id', NULL")
                    .executeUpdate();
        } catch (Exception e) {
            log.debug("Impossible de réinitialiser SESSION_CONTEXT user_id: {}", e.getMessage());
        }
    }
}
