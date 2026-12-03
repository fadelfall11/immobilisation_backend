package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.MouvementResponse;
import com.antlantconsult.immobilisation_backend.entity.Mouvement;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MouvementMapper {

    @Mapping(source = "immobilisation.id",       target = "immobilisationId")
    @Mapping(source = "immobilisation.codeFull", target = "immobilisationCodeFull")
    MouvementResponse toResponse(Mouvement mouvement);
}
