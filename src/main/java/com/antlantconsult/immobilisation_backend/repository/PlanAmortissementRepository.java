package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.PlanAmortissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PlanAmortissementRepository extends JpaRepository<PlanAmortissement, Long> {
    List<PlanAmortissement> findByImmobilisationIdOrderByAnneeAsc(Long immobilisationId);
    boolean existsByImmobilisationId(Long immobilisationId);

    List<PlanAmortissement> findByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeAsc(
            Long immobilisationId, Integer annee);

    List<PlanAmortissement> findByImmobilisationIdAndAnneeGreaterThanOrderByAnneeAsc(
            Long immobilisationId, Integer annee);

    java.util.Optional<PlanAmortissement> findTopByImmobilisationIdAndAnneeLessThanEqualOrderByAnneeDesc(
            Long immobilisationId, Integer annee);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM PlanAmortissement p WHERE p.immobilisation.id = :immobilisationId")
    void deleteByImmobilisationId(@Param("immobilisationId") Long immobilisationId);
}
