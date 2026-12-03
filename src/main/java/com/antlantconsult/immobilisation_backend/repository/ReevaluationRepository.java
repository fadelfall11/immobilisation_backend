package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.Reevaluation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

public interface ReevaluationRepository extends JpaRepository<Reevaluation, Long> {
    boolean existsByImmobilisationIdAndDateReevaluation(Long immobilisationId, java.time.LocalDate dateReevaluation);

    @EntityGraph(attributePaths = "immobilisation")
    List<Reevaluation> findByImmobilisationIdOrderByDateReevaluationDesc(Long immobilisationId);

    @EntityGraph(attributePaths = "immobilisation")
    List<Reevaluation> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "immobilisation")
    Page<Reevaluation> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    Optional<Reevaluation> findFirstByImmobilisationIdOrderByDateReevaluationDesc(Long immobilisationId);
}
