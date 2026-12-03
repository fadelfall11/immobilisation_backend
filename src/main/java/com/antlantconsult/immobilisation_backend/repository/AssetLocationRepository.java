package com.antlantconsult.immobilisation_backend.repository;

import com.antlantconsult.immobilisation_backend.entity.AssetLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetLocationRepository extends JpaRepository<AssetLocation, Long> {

    @Query("SELECT l FROM AssetLocation l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH l.geoRef " +
           "WHERE l.deletedAt IS NULL " +
           "ORDER BY l.sortOrder ASC, l.label ASC")
    List<AssetLocation> findAllActive();

    @Query("SELECT l FROM AssetLocation l " +
           "LEFT JOIN FETCH l.parent " +
           "LEFT JOIN FETCH l.geoRef " +
           "WHERE l.deletedAt IS NULL AND l.id = :id")
    Optional<AssetLocation> findActiveById(@Param("id") Long id);

    @Query("SELECT l FROM AssetLocation l " +
           "WHERE l.deletedAt IS NULL AND UPPER(l.code) = UPPER(:code)")
    Optional<AssetLocation> findActiveByCode(@Param("code") String code);

    @Query("SELECT CASE WHEN COUNT(l) > 0 THEN true ELSE false END FROM AssetLocation l " +
           "WHERE l.deletedAt IS NULL AND UPPER(l.code) = UPPER(:code) AND (:excludeId IS NULL OR l.id <> :excludeId)")
    boolean existsActiveCode(@Param("code") String code, @Param("excludeId") Long excludeId);

    @Query("SELECT l FROM AssetLocation l " +
           "WHERE l.deletedAt IS NULL AND l.parentId = :parentId " +
           "ORDER BY l.sortOrder ASC, l.label ASC")
    List<AssetLocation> findActiveByParentId(@Param("parentId") Long parentId);

    @Query("SELECT CASE WHEN COUNT(l) > 0 THEN true ELSE false END FROM AssetLocation l " +
           "WHERE l.deletedAt IS NULL AND l.parentId = :parentId")
    boolean existsActiveChildren(@Param("parentId") Long parentId);
}
