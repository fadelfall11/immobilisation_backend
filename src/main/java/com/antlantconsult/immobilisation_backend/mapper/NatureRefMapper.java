package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.NatureRefResponse;
import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface NatureRefMapper {
    NatureRefResponse toResponse(NatureRef natureRef);
}
