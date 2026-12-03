package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.AssetLocationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.AssetLocationResponse;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationListResponse;
import com.antlantconsult.immobilisation_backend.dto.LocationDashboardResponse;
import com.antlantconsult.immobilisation_backend.entity.AssetLocation;

import java.util.List;

public interface AssetLocationService {
    List<AssetLocationResponse> getTree();
    List<AssetLocationResponse> search(String query, String locationType, Long parentId);
    AssetLocationResponse getById(Long id);
    AssetLocationResponse create(AssetLocationCreateRequest request, Integer userId);
    AssetLocationResponse update(Long id, AssetLocationCreateRequest request, Integer userId);
    void delete(Long id, Integer userId);
    List<ImmobilisationListResponse> getImmobilisations(Long locationId, String etat, String search);
    LocationDashboardResponse getDashboard();
    AssetLocation getRequiredRoom(Long id);
}
