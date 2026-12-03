package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.Mouvement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MouvementRepository extends JpaRepository<Mouvement, Long> {

    @Query("SELECT m FROM Mouvement m JOIN FETCH m.immobilisation WHERE m.immobilisation.id = :immobilisationId ORDER BY m.dateMouvement DESC")
    List<Mouvement> findByImmobilisationId(@Param("immobilisationId") Long immobilisationId);

    @Query("SELECT m FROM Mouvement m JOIN FETCH m.immobilisation WHERE m.dateMouvement BETWEEN :dateDebut AND :dateFin ORDER BY m.dateMouvement DESC")
    List<Mouvement> findByDateMouvementBetween(
            @Param("dateDebut") LocalDateTime dateDebut,
            @Param("dateFin") LocalDateTime dateFin
    );

    @Query("SELECT m FROM Mouvement m JOIN FETCH m.immobilisation ORDER BY m.dateMouvement DESC")
    List<Mouvement> findAllOrderByDateDesc();

    @Query(value = "SELECT m FROM Mouvement m JOIN FETCH m.immobilisation ORDER BY m.dateMouvement DESC, m.id DESC",
           countQuery = "SELECT COUNT(m) FROM Mouvement m")
    Page<Mouvement> findAllPageOrderByDateDesc(Pageable pageable);
}
