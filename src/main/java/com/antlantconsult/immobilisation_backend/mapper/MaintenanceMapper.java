package com.antlantconsult.immobilisation_backend.mapper;

import com.antlantconsult.immobilisation_backend.dto.MaintenanceResponse;
import com.antlantconsult.immobilisation_backend.entity.Maintenance;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MaintenanceMapper {
    @Mapping(source = "immobilisation.id", target = "immobilisationId")
    @Mapping(source = "dateIntervention", target = "dateIntervention")
    @Mapping(source = "cout", target = "cout")
    MaintenanceResponse toResponse(Maintenance maintenance);
}
