package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.AnalyticRef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AnalyticRefRepository extends JpaRepository<AnalyticRef, String> {
    Optional<AnalyticRef> findByAnalyticCode(String analyticCode);
}
