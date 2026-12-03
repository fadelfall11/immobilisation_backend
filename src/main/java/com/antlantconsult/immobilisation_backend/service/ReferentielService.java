package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.AnalyticRefResponse;
import com.antlantconsult.immobilisation_backend.dto.GeoRefResponse;
import com.antlantconsult.immobilisation_backend.dto.NatureRefResponse;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;

import java.util.List;

public interface ReferentielService {
    List<GeoRefResponse> getAllGeoRefs();
    GeoRef getGeoRefById(String geoCode);
    GeoRef createGeoRef(GeoRef geoRef, Integer userId);
    void deleteGeoRef(String geoCode);

    List<AnalyticRefResponse> getAllAnalyticRefs();
    AnalyticRef getAnalyticRefById(String analyticCode);
    AnalyticRef createAnalyticRef(Object analyticRef, Integer userId);
    void deleteAnalyticRef(String analyticCode);

    List<NatureRefResponse> getAllNatureRefs();
    NatureRef getNatureRefById(String natureCode);
    NatureRef createNatureRef(Object natureRef, Integer userId);
    void deleteNatureRef(String natureCode);
}
