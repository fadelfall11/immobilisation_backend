package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.MaintenanceCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.MaintenanceResponse;

import java.util.List;

public interface MaintenanceService {
    MaintenanceResponse createMaintenance(MaintenanceCreateRequest request, Integer userId);
    List<MaintenanceResponse> getByImmobilisationId(Long immobilisationId);
}
