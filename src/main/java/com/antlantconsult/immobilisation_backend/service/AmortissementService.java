package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.AmortissementCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.AmortissementResponse;

import java.util.List;

public interface AmortissementService {
    AmortissementResponse createAmortissement(AmortissementCreateRequest request, Integer userId);
    List<AmortissementResponse> getByImmobilisationId(Long immobilisationId);
}
