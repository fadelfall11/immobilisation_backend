package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.ReevaluationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ReevaluationResponse;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.Reevaluation;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.ReevaluationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReevaluationServiceImpl {

    private final ReevaluationRepository   reevaluationRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final AmortissementCalculService calculService;

    @Transactional
    public ReevaluationResponse creerReevaluation(ReevaluationCreateRequest req, Integer userId) {
        Immobilisation immo = immobilisationRepository.findByIdForUpdate(req.getImmobilisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée: " + req.getImmobilisationId()));
        if (immo.getDeletedAt() != null || "CEDE".equals(immo.getEtat())) {
            throw new com.antlantconsult.immobilisation_backend.exception.BusinessException(
                    "Une immobilisation supprimée ou cédée ne peut pas être réévaluée.");
        }
        if (immo.getDateAcquisition() != null && req.getDateReevaluation().isBefore(immo.getDateAcquisition())) {
            throw new com.antlantconsult.immobilisation_backend.exception.BusinessException(
                    "La date de réévaluation ne peut pas précéder la date d'acquisition.");
        }
        Reevaluation derniere = reevaluationRepository
                .findFirstByImmobilisationIdOrderByDateReevaluationDesc(immo.getId())
                .orElse(null);
        if (derniere != null && req.getDateReevaluation().isBefore(derniere.getDateReevaluation())) {
            throw new BusinessException(
                    "Une réévaluation ne peut pas précéder une réévaluation déjà enregistrée.");
        }
        if (reevaluationRepository.existsByImmobilisationIdAndDateReevaluation(
                immo.getId(), req.getDateReevaluation())) {
            throw new BusinessException("Une réévaluation existe déjà pour cette date.");
        }

        BigDecimal ancienneValeur  = immo.getValeur() != null ? immo.getValeur() : BigDecimal.ZERO;
        BigDecimal nouvelleValeur  = req.getNouvelleValeur();
        BigDecimal ecart           = nouvelleValeur.subtract(ancienneValeur);

        Reevaluation reeval = Reevaluation.builder()
                .immobilisation(immo)
                .dateReevaluation(req.getDateReevaluation())
                .normeAppliquee(req.getNormeAppliquee())
                .ancienneValeur(ancienneValeur)
                .nouvelleValeur(nouvelleValeur)
                .ecartReevaluation(ecart)
                .commentaire(req.getCommentaire())
                .createdBy(userId)
                .createdAt(LocalDateTime.now())
                .build();

        Reevaluation saved = reevaluationRepository.save(reeval);

        // Mettre à jour la valeur de l'immobilisation et recalculer le plan
        immo.setValeur(nouvelleValeur);
        immo.setUpdatedAt(LocalDateTime.now());
        immo.setUpdatedBy(userId);
        Immobilisation updated = immobilisationRepository.save(immo);
        calculService.recalculerProspectivement(updated, req.getDateReevaluation());

        log.info("Réévaluation créée: immo {} ({} → {} | écart={})", immo.getCodeFull(), ancienneValeur, nouvelleValeur, ecart);
        return toResponse(saved);
    }

    public List<ReevaluationResponse> getAll() {
        return reevaluationRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<ReevaluationResponse> getPage(Pageable pageable) {
        return reevaluationRepository.findAllByOrderByCreatedAtDescIdDesc(pageable).map(this::toResponse);
    }

    public List<ReevaluationResponse> getByImmobilisation(Long immoId) {
        return reevaluationRepository.findByImmobilisationIdOrderByDateReevaluationDesc(immoId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    private ReevaluationResponse toResponse(Reevaluation r) {
        Immobilisation immo = r.getImmobilisation();
        return ReevaluationResponse.builder()
                .id(r.getId())
                .immobilisationId(immo != null ? immo.getId() : null)
                .immobilisationLibelle(immo != null ? immo.getLibelle() : null)
                .immobilisationCode(immo != null ? immo.getCodeFull() : null)
                .dateReevaluation(r.getDateReevaluation())
                .normeAppliquee(r.getNormeAppliquee())
                .ancienneValeur(r.getAncienneValeur())
                .nouvelleValeur(r.getNouvelleValeur())
                .ecartReevaluation(r.getEcartReevaluation())
                .commentaire(r.getCommentaire())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
