package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.Immobilisation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

@Repository
public interface ImmobilisationRepository extends JpaRepository<Immobilisation, Long> {

    @Query("SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL ORDER BY i.createdAt DESC")
    List<Immobilisation> findAllByDeletedAtIsNull();

    @Query(value = "SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL ORDER BY i.createdAt DESC, i.id DESC",
           countQuery = "SELECT COUNT(i) FROM Immobilisation i WHERE i.deletedAt IS NULL")
    Page<Immobilisation> findPageByDeletedAtIsNull(Pageable pageable);

    @Query(value = "SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL AND i.currentGeoCode = :geoCode ORDER BY i.codeFull, i.id",
           countQuery = "SELECT COUNT(i) FROM Immobilisation i WHERE i.deletedAt IS NULL AND i.currentGeoCode = :geoCode")
    Page<Immobilisation> findPageByGeoCode(@Param("geoCode") String geoCode, Pageable pageable);

    long countByDeletedAtIsNull();

    boolean existsByCodeFull(String codeFull);

    boolean existsByBarcodeValue(String barcodeValue);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Immobilisation i WHERE i.id = :id")
    Optional<Immobilisation> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT COALESCE(SUM(i.valeur), 0) FROM Immobilisation i WHERE i.deletedAt IS NULL")
    BigDecimal sumActiveValues();

    @Query("SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL AND i.id = :id")
    Optional<Immobilisation> findDetailedById(@Param("id") Long id);

    @Query("SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL AND i.codeFull = :codeFull")
    Optional<Immobilisation> findByCodeFull(@Param("codeFull") String codeFull);

    @Query("SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL AND i.barcodeValue = :barcodeValue")
    Optional<Immobilisation> findByBarcodeValue(@Param("barcodeValue") String barcodeValue);

    @Query("SELECT i FROM Immobilisation i " +
           "LEFT JOIN FETCH i.geoRef " +
           "LEFT JOIN FETCH i.analyticRef " +
           "LEFT JOIN FETCH i.natureRef " +
           "LEFT JOIN FETCH i.location l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH i.fournisseur " +
           "WHERE i.deletedAt IS NULL AND i.currentGeoCode = :geoCode ORDER BY i.codeFull")
    List<Immobilisation> findByGeoCode(@Param("geoCode") String geoCode);
}
