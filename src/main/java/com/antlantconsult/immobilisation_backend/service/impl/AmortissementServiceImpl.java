package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.AmortissementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.AmortissementResponse;
import com.antlantconsult.immobilisation_backend.entity.Amortissement;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.AmortissementMapper;
import com.antlantconsult.immobilisation_backend.repository.AmortissementRepository;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.PlanAmortissementRepository;
import com.antlantconsult.immobilisation_backend.service.AmortissementService;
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
public class AmortissementServiceImpl implements AmortissementService {
    private final AmortissementRepository amortissementRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final PlanAmortissementRepository planAmortissementRepository;
    private final AmortissementMapper amortissementMapper;

    @Override
    @Transactional
    public AmortissementResponse createAmortissement(AmortissementCreateRequest request, Integer userId) {
        Immobilisation immobilisation = immobilisationRepository.findByIdForUpdate(request.getImmobilisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));

        if (immobilisation.getDeletedAt() != null) {
            throw new BusinessException("Impossible d'amortir une immobilisation supprimée");
        }
        if ("CEDE".equals(immobilisation.getEtat())) {
            throw new BusinessException("Impossible d'amortir une immobilisation cédée");
        }
        if (planAmortissementRepository.existsByImmobilisationId(request.getImmobilisationId())) {
            throw new BusinessException(
                    "Un plan automatique existe; les amortissements manuels ne peuvent pas être ajoutés en parallèle.");
        }

        if (amortissementRepository.findByImmobilisationIdAndPeriode(
                request.getImmobilisationId(), 
                request.getPeriode()
        ).isPresent()) {
            throw new BusinessException("Un amortissement existe déjà pour cette période: " + request.getPeriode());
        }

        Amortissement amortissement = Amortissement.builder()
                .immobilisation(immobilisation)
                .periode(request.getPeriode())
                .montantAmorti(request.getMontantAmorti())
                .valeurNette(request.getValeurNette())
                .dateCalcul(request.getDateCalcul())
                .createdAt(LocalDateTime.now())
                .build();

        Amortissement saved = amortissementRepository.save(amortissement);
        log.info("Amortissement créé: {} pour immobilisation: {} par utilisateur: {}", 
                request.getPeriode(), immobilisation.getCodeFull(), userId);

        return amortissementMapper.toResponse(saved);
    }

    @Override
    public List<AmortissementResponse> getByImmobilisationId(Long immobilisationId) {
        immobilisationRepository.findById(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));

        return amortissementRepository.findByImmobilisationId(immobilisationId).stream()
                .map(amortissementMapper::toResponse)
                .collect(Collectors.toList());
    }
}
