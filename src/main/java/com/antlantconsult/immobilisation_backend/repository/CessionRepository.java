package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.Cession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

public interface CessionRepository extends JpaRepository<Cession, Long> {
    @EntityGraph(attributePaths = "immobilisation")
    List<Cession> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "immobilisation")
    Page<Cession> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "immobilisation")
    Optional<Cession> findById(Long id);

    @EntityGraph(attributePaths = "immobilisation")
    Optional<Cession> findByImmobilisationId(Long immobilisationId);

    boolean existsByImmobilisationId(Long immobilisationId);
}
