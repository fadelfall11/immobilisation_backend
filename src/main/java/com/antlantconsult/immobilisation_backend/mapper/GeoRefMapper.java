package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.GeoRefResponse;
import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface GeoRefMapper {
    GeoRefResponse toResponse(GeoRef geoRef);
}
