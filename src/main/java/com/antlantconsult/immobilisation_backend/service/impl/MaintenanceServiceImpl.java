package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.MaintenanceCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MaintenanceResponse;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.Maintenance;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.MaintenanceMapper;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.MaintenanceRepository;
import com.antlantconsult.immobilisation_backend.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MaintenanceServiceImpl implements MaintenanceService {
    private final MaintenanceRepository maintenanceRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final MaintenanceMapper maintenanceMapper;

    @Override
    @Transactional
    public MaintenanceResponse createMaintenance(MaintenanceCreateRequest request, Integer userId) {
        Immobilisation immobilisation = immobilisationRepository.findById(request.getImmobilisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));

        if (immobilisation.getDeletedAt() != null) {
            throw new BusinessException("Impossible de créer une maintenance pour une immobilisation supprimée");
        }

        Maintenance maintenance = Maintenance.builder()
                .immobilisation(immobilisation)
                .typeMaintenance(request.getTypeMaintenance())
                .dateIntervention(request.getDateIntervention())
                .cout(request.getCout())
                .prestataire(request.getPrestataire())
                .commentaire(request.getCommentaire())
                .createdAt(LocalDateTime.now())
                .createdBy(userId)
                .build();

        Maintenance saved = maintenanceRepository.save(maintenance);
        log.info("Maintenance créée: {} pour immobilisation: {} par utilisateur: {}", 
                request.getTypeMaintenance(), immobilisation.getCodeFull(), userId);

        return maintenanceMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaintenanceResponse> getByImmobilisationId(Long immobilisationId) {
        immobilisationRepository.findById(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));

        return maintenanceRepository.findByImmobilisationId(immobilisationId).stream()
                .map(maintenanceMapper::toResponse)
                .collect(Collectors.toList());
    }
}
