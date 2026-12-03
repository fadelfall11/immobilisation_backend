package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.InventaireLigne;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface InventaireLigneRepository extends JpaRepository<InventaireLigne, Long> {
    interface SessionScanStats {
        long getTotal();
        long getScanned();
    }

    @EntityGraph(attributePaths = {"immobilisation", "session"})
    List<InventaireLigne> findBySessionId(Long sessionId);

    @EntityGraph(attributePaths = {"immobilisation", "session"})
    Optional<InventaireLigne> findBySessionIdAndImmobilisationId(Long sessionId, Long immobilisationId);

    long countBySessionIdAndPresentTrue(Long sessionId);
    long countBySessionId(Long sessionId);

    @Query(value = """
            SELECT COUNT_BIG(*) AS total,
                   COALESCE(SUM(CASE WHEN present = 1 THEN CONVERT(BIGINT, 1) ELSE CONVERT(BIGINT, 0) END), 0) AS scanned
              FROM dbo.inventaire_lignes
             WHERE session_id = :sessionId
            """, nativeQuery = true)
    SessionScanStats getSessionScanStats(@Param("sessionId") Long sessionId);

    @Modifying
    @Query(value = """
            INSERT INTO dbo.inventaire_lignes
                (session_id, immobilisation_id, present, ecart_constate)
            SELECT :sessionId, i.id, 0, 0
              FROM dbo.immobilisations i
              WHERE i.deleted_at IS NULL
                AND (i.etat IS NULL OR i.etat <> 'CEDE')
            """, nativeQuery = true)
    int initializeAllAssets(@Param("sessionId") Long sessionId);

    @Modifying
    @Query(value = """
            INSERT INTO dbo.inventaire_lignes
                (session_id, immobilisation_id, present, ecart_constate)
            SELECT :sessionId, i.id, 0, 0
              FROM dbo.immobilisations i
             WHERE i.deleted_at IS NULL
                AND (i.etat IS NULL OR i.etat <> 'CEDE')
               AND i.location_id IN (:locationIds)
            """, nativeQuery = true)
    int initializeAssetsAtLocations(
            @Param("sessionId") Long sessionId,
            @Param("locationIds") List<Long> locationIds);

    @Modifying
    @Query("UPDATE InventaireLigne l SET l.ecartConstate = true WHERE l.session.id = :sessionId AND l.present = false")
    int markMissingAssetsAsDiscrepancies(@Param("sessionId") Long sessionId);
}
