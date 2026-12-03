package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.ImmobilisationListResponse;
import com.antlantconsult.immobilisation_backend.dto.ImmobilisationResponse;
import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ImmobilisationMapper {

    // geoRef, analyticRef, natureRef sont les @ManyToOne read-only sur l'entité
    @Mapping(source = "geoRef.libelle",      target = "geoLibelle")
    @Mapping(source = "analyticRef.libelle", target = "analyticLibelle")
    @Mapping(source = "natureRef.libelle",   target = "natureLibelle")
    @Mapping(source = "fournisseur.nom",     target = "fournisseurNom")
    @Mapping(source = "location.code",       target = "locationCode")
    @Mapping(source = "location.label",      target = "locationLabel")
    @Mapping(source = "location.locationType", target = "locationType")
    ImmobilisationResponse toResponse(Immobilisation immobilisation);

    @Mapping(source = "geoRef.libelle", target = "geoLibelle")
    @Mapping(source = "location.code", target = "locationCode")
    @Mapping(source = "location.label", target = "locationLabel")
    @Mapping(source = "location.locationType", target = "locationType")
    ImmobilisationListResponse toListResponse(Immobilisation immobilisation);
}
