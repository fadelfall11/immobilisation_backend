package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.ImmobilisationCreateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationEtatUpdateRequest;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationListResponse;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public interface ImmobilisationService {
    ImmobilisationResponse createImmobilisation(ImmobilisationCreateRequest request, Integer userId);
    ImmobilisationResponse getById(Long id);
    List<ImmobilisationListResponse> getAll();
    Page<ImmobilisationListResponse> getPage(Pageable pageable);
    ImmobilisationResponse getByCodeFull(String codeFull);
    ImmobilisationResponse getByBarcode(String barcodeValue);
    List<ImmobilisationListResponse> getByGeoCode(String geoCode);
    Page<ImmobilisationListResponse> getPageByGeoCode(String geoCode, Pageable pageable);
    void deleteImmobilisation(Long id, Integer userId);
    ImmobilisationResponse updateEtat(Long id, ImmobilisationEtatUpdateRequest request, Integer userId);
    ImmobilisationResponse transferer(Long id, String geoDestination, Integer userId);
    ImmobilisationResponse scanner(String barcodeValue, String geoCode, Integer userId);
    ImmobilisationResponse updateImmobilisation(Long id, ImmobilisationCreateRequest request, Integer userId);
    void writeImmobilisationsReportPdf(OutputStream outputStream) throws IOException;
}
