package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.Amortissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmortissementRepository extends JpaRepository<Amortissement, Long> {
    boolean existsByImmobilisationId(Long immobilisationId);

    @Query("SELECT a FROM Amortissement a WHERE a.immobilisation.id = :immobilisationId ORDER BY a.dateCalcul DESC")
    List<Amortissement> findByImmobilisationId(@Param("immobilisationId") Long immobilisationId);

    @Query("SELECT a FROM Amortissement a WHERE a.immobilisation.id = :immobilisationId AND a.periode = :periode")
    Optional<Amortissement> findByImmobilisationIdAndPeriode(
            @Param("immobilisationId") Long immobilisationId,
            @Param("periode") String periode
    );
}
