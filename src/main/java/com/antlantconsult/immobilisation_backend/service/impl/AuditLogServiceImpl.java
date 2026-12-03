package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.AuditLogFilterRequest;
import com.antlantconsult.immobilisation_backend.dto.AuditLogResponse;
import com.antlantconsult.immobilisation_backend.entity.AuditLog;
import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.AuditLogRepository;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import com.antlantconsult.immobilisation_backend.service.AuditLogService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ObjectMapper objectMapper;

    @Override
    public void logAction(String tableName, String recordId, String action, Integer userId, String details) {
        AuditLog log = AuditLog.builder()
                .tableName(tableName)
                .recordId(recordId)
                .action(action)
                .changedBy(userId)
                .changedAt(LocalDateTime.now())
                .details(details)
                .build();
        auditLogRepository.save(log);
    }

    @Override
    public void logAction(String tableName, String recordId, String action, Integer userId, Map<String, ?> details) {
        try {
            logAction(tableName, recordId, action, userId, objectMapper.writeValueAsString(details));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Impossible de sérialiser les détails de l'audit.", ex);
        }
    }

    @Override
    public List<AuditLogResponse> getAllAuditLogs(AuditLogFilterRequest filters) {
        Specification<AuditLog> spec = buildSpecification(filters);
        List<AuditLog> logs = auditLogRepository.findAll(spec);
        return toResponses(logs);
    }

    @Override
    public List<AuditLogResponse> getAuditLogsByUser(Integer userId, AuditLogFilterRequest filters) {
        if (filters == null) {
            filters = AuditLogFilterRequest.builder().build();
        }
        AuditLogFilterRequest userFilters = AuditLogFilterRequest.builder()
                .userId(userId)
                .action(filters.getAction())
                .tableName(filters.getTableName())
                .startDate(filters.getStartDate())
                .endDate(filters.getEndDate())
                .build();
        return getAllAuditLogs(userFilters);
    }

    @Override
    public Page<AuditLogResponse> getAuditLogPage(AuditLogFilterRequest filters, Pageable pageable) {
        Page<AuditLog> page = auditLogRepository.findAll(buildSpecification(filters), pageable);
        return new PageImpl<>(toResponses(page.getContent()), pageable, page.getTotalElements());
    }

    @Override
    public AuditLogResponse getAuditLogById(Long id) {
        AuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log non trouvé: " + id));
        return toResponses(List.of(log)).get(0);
    }

    private List<AuditLogResponse> toResponses(List<AuditLog> logs) {
        List<Integer> userIds = logs.stream()
                .map(AuditLog::getChangedBy)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());
        Map<Integer, Utilisateur> usersById = utilisateurRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(Utilisateur::getId, Function.identity()));
        return logs.stream().map(log -> toResponse(log, usersById)).collect(Collectors.toList());
    }

    private Specification<AuditLog> buildSpecification(AuditLogFilterRequest filters) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filters != null) {
                if (filters.getUserId() != null) {
                    predicates.add(cb.equal(root.get("changedBy"), filters.getUserId()));
                }
                if (filters.getAction() != null && !filters.getAction().isBlank()) {
                    predicates.add(cb.equal(root.get("action"), filters.getAction()));
                }
                if (filters.getTableName() != null && !filters.getTableName().isBlank()) {
                    predicates.add(cb.equal(root.get("tableName"), filters.getTableName()));
                }
                if (filters.getStartDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("changedAt"), filters.getStartDate()));
                }
                if (filters.getEndDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("changedAt"), filters.getEndDate()));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private AuditLogResponse toResponse(AuditLog log, Map<Integer, Utilisateur> usersById) {
        String username = null;
        String fullName = null;
        if (log.getChangedBy() != null) {
            Utilisateur user = usersById.get(log.getChangedBy());
            if (user != null) {
                username = user.getUsername();
                fullName = user.getPrenom() + " " + user.getNom();
            }
        }

        return AuditLogResponse.builder()
                .id(log.getId())
                .tableName(log.getTableName())
                .recordId(log.getRecordId())
                .action(log.getAction())
                .changedBy(log.getChangedBy())
                .changedByUsername(username)
                .changedByFullName(fullName)
                .changedAt(log.getChangedAt())
                .details(log.getDetails())
                .build();
    }
}
