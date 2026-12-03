package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.SessionInventaire;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface SessionInventaireRepository extends JpaRepository<SessionInventaire, Long> {
    List<SessionInventaire> findAllByOrderByCreatedAtDesc();
    Page<SessionInventaire> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
    List<SessionInventaire> findByStatut(String statut);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SessionInventaire s WHERE s.id = :id")
    Optional<SessionInventaire> findByIdForUpdate(@Param("id") Long id);
}
