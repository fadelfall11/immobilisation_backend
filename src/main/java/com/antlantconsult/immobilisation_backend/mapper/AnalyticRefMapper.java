package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.AnalyticRefResponse;
import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AnalyticRefMapper {
    AnalyticRefResponse toResponse(AnalyticRef analyticRef);
}
