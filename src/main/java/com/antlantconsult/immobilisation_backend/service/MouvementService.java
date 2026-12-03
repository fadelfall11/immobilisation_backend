package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.MouvementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MouvementResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface MouvementService {
    MouvementResponse createMouvement(MouvementCreateRequest request, Integer userId);
    List<MouvementResponse> getByImmobilisationId(Long immobilisationId);
    List<MouvementResponse> getAll();
    Page<MouvementResponse> getPage(Pageable pageable);
    List<MouvementResponse> getByDateRange(LocalDateTime dateDebut, LocalDateTime dateFin);
}
