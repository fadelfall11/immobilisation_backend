package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.AmortissementResponse;
import com.antlantconsult.immobilisation_backend.entity.Amortissement;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AmortissementMapper {
    @Mapping(source = "immobilisation.id", target = "immobilisationId")
    AmortissementResponse toResponse(Amortissement amortissement);
}
