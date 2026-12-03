package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.MouvementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MouvementResponse;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import com.antlantconsult.immobilisation_backend.entity.Mouvement;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.MouvementMapper;
import com.antlantconsult.immobilisation_backend.repository.ImmobilisationRepository;
import com.antlantconsult.immobilisation_backend.repository.MouvementRepository;
import com.antlantconsult.immobilisation_backend.service.MouvementService;
import com.antlantconsult.immobilisation_backend.util.DbSessionContextHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MouvementServiceImpl implements MouvementService {

    private final MouvementRepository      mouvementRepository;
    private final ImmobilisationRepository immobilisationRepository;
    private final MouvementMapper          mouvementMapper;
    private final DbSessionContextHelper   dbSessionContextHelper;

    @Override
    @Transactional
    public MouvementResponse createMouvement(MouvementCreateRequest request, Integer userId) {
        Immobilisation immobilisation = immobilisationRepository.findById(request.getImmobilisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));

        dbSessionContextHelper.setUserId(userId);

        String origineGeo = normalize(request.getOrigineGeo());
        String destinationGeo = normalize(request.getDestinationGeo());
        validateGeoLength(origineGeo, "origineGeo");
        validateGeoLength(destinationGeo, "destinationGeo");

        Mouvement mouvement = Mouvement.builder()
                .immobilisation(immobilisation)
                .typeMouvement(request.getTypeMouvement().trim().toUpperCase())
                .dateMouvement(LocalDateTime.now())
                .origineGeo(origineGeo)
                .destinationGeo(destinationGeo)
                .commentaire(request.getCommentaire())
                .createdAt(LocalDateTime.now())
                .createdBy(userId)
                .build();

        Mouvement saved = mouvementRepository.save(mouvement);
        log.info("Mouvement créé: {} pour immobilisation: {} par userId: {}",
                mouvement.getTypeMouvement(), immobilisation.getCodeFull(), userId);
        return mouvementMapper.toResponse(saved);
    }

    @Override
    public List<MouvementResponse> getByImmobilisationId(Long immobilisationId) {
        immobilisationRepository.findById(immobilisationId)
                .orElseThrow(() -> new ResourceNotFoundException("Immobilisation non trouvée"));
        return mouvementRepository.findByImmobilisationId(immobilisationId).stream()
                .map(mouvementMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<MouvementResponse> getAll() {
        return mouvementRepository.findAllOrderByDateDesc().stream()
                .map(mouvementMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MouvementResponse> getPage(Pageable pageable) {
        return mouvementRepository.findAllPageOrderByDateDesc(pageable)
                .map(mouvementMapper::toResponse);
    }

    @Override
    public List<MouvementResponse> getByDateRange(LocalDateTime dateDebut, LocalDateTime dateFin) {
        return mouvementRepository.findByDateMouvementBetween(dateDebut, dateFin).stream()
                .map(mouvementMapper::toResponse)
                .collect(Collectors.toList());
    }

    private String normalize(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    private void validateGeoLength(String geoCode, String fieldName) {
        if (geoCode != null && geoCode.length() > 10) {
            throw new BusinessException("Le code géographique " + fieldName + " ne doit pas dépasser 10 caractères");
        }
    }
}
