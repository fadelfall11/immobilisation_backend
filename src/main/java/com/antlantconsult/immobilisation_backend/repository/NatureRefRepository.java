package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.NatureRef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NatureRefRepository extends JpaRepository<NatureRef, String> {
    Optional<NatureRef> findByNatureCode(String natureCode);
}
