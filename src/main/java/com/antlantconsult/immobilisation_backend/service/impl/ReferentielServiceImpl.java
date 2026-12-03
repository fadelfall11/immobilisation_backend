package com.antlantconsult.immobilisation_backend.service.impl;

import com.antlantconsult.immobilisation_backend.dto.AnalyticRefResponse;
import com.antlantconsult.immobilisation_backend.dto.GeoRefResponse;
import com.antlantconsult.immobilisation_backend.dto.NatureRefResponse;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import com.antlantconsult.immobilisation_backend.exception.BusinessException;
import com.antlantconsult.immobilisation_backend.exception.ResourceNotFoundException;
import com.antlantconsult.immobilisation_backend.mapper.AnalyticRefMapper;
import com.antlantconsult.immobilisation_backend.mapper.GeoRefMapper;
import com.antlantconsult.immobilisation_backend.mapper.NatureRefMapper;
import com.antlantconsult.immobilisation_backend.repository.AnalyticRefRepository;
import com.antlantconsult.immobilisation_backend.repository.GeoRefRepository;
import com.antlantconsult.immobilisation_backend.repository.NatureRefRepository;
import com.antlantconsult.immobilisation_backend.service.ReferentielService;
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
public class ReferentielServiceImpl implements ReferentielService {
    private final GeoRefRepository geoRefRepository;
    private final AnalyticRefRepository analyticRefRepository;
    private final NatureRefRepository natureRefRepository;
    private final GeoRefMapper geoRefMapper;
    private final AnalyticRefMapper analyticRefMapper;
    private final NatureRefMapper natureRefMapper;

    @Override
    public List<GeoRefResponse> getAllGeoRefs() {
        return geoRefRepository.findAll().stream()
                .map(geoRefMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public GeoRef getGeoRefById(String geoCode) {
        return geoRefRepository.findById(geoCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel géo non trouvé: " + geoCode));
    }

    @Override
    @Transactional
    public GeoRef createGeoRef(GeoRef geoRef, Integer userId) {
        if (geoRefRepository.findByGeoCode(geoRef.getGeoCode()).isPresent()) {
            throw new BusinessException("Ce code géo existe déjà");
        }

        geoRef.setCreatedAt(LocalDateTime.now());
        return geoRefRepository.save(geoRef);
    }

    @Override
    @Transactional
    public void deleteGeoRef(String geoCode) {
        GeoRef geoRef = geoRefRepository.findById(geoCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel géo non trouvé: " + geoCode));
        geoRefRepository.delete(geoRef);
    }

    @Override
    public List<AnalyticRefResponse> getAllAnalyticRefs() {
        return analyticRefRepository.findAll().stream()
                .map(analyticRefMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public AnalyticRef getAnalyticRefById(String analyticCode) {
        return analyticRefRepository.findById(analyticCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel analytique non trouvé: " + analyticCode));
    }

    @Override
    @Transactional
    public AnalyticRef createAnalyticRef(Object analyticRefObj, Integer userId) {
        AnalyticRef analyticRef = (AnalyticRef) analyticRefObj;
        if (analyticRefRepository.findByAnalyticCode(analyticRef.getAnalyticCode()).isPresent()) {
            throw new BusinessException("Ce code analytique existe déjà");
        }

        analyticRef.setCreatedAt(LocalDateTime.now());
        return analyticRefRepository.save(analyticRef);
    }

    @Override
    @Transactional
    public void deleteAnalyticRef(String analyticCode) {
        AnalyticRef analyticRef = analyticRefRepository.findById(analyticCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel analytique non trouvé: " + analyticCode));
        analyticRefRepository.delete(analyticRef);
    }

    @Override
    public List<NatureRefResponse> getAllNatureRefs() {
        return natureRefRepository.findAll().stream()
                .map(natureRefMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public NatureRef getNatureRefById(String natureCode) {
        return natureRefRepository.findById(natureCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel nature non trouvé: " + natureCode));
    }

    @Override
    @Transactional
    public NatureRef createNatureRef(Object natureRefObj, Integer userId) {
        NatureRef natureRef = (NatureRef) natureRefObj;
        if (natureRefRepository.findByNatureCode(natureRef.getNatureCode()).isPresent()) {
            throw new BusinessException("Ce code nature existe déjà");
        }

        natureRef.setCreatedAt(LocalDateTime.now());
        return natureRefRepository.save(natureRef);
    }

    @Override
    @Transactional
    public void deleteNatureRef(String natureCode) {
        NatureRef natureRef = natureRefRepository.findById(natureCode)
                .orElseThrow(() -> new ResourceNotFoundException("Référentiel nature non trouvé: " + natureCode));
        natureRefRepository.delete(natureRef);
    }
}
