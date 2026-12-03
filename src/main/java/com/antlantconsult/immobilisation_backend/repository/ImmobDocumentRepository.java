package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.ImmobDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ImmobDocumentRepository extends JpaRepository<ImmobDocument, Long> {
    @Query("SELECT d FROM ImmobDocument d WHERE d.immobilisation.id = :immobilisationId")
    List<ImmobDocument> findByImmobilisationId(@Param("immobilisationId") Long immobilisationId);
}
