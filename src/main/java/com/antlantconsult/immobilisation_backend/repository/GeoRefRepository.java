package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.GeoRef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GeoRefRepository extends JpaRepository<GeoRef, String> {
    Optional<GeoRef> findByGeoCode(String geoCode);
}
