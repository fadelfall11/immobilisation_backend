-- ============================================================
-- SCRIPT MAÎTRE – Exécuter dans l'ordre pour initialiser la BDD
-- ============================================================
PRINT '=== ÉTAPE 1 : Migration v1 (base et schéma initial) ===';
GO
:r migration_v1_base_schema.sql

PRINT '=== ÉTAPE 2 : Migration utilisateurs ===';
GO
:r migration_utilisateurs.sql

PRINT '=== ÉTAPE 3 : Migration v2 (plans, cessions, réévaluations, inventaires) ===';
GO
:r migration_v2.sql

PRINT '=== ÉTAPE 4 : Migration v3 (élargissement colonnes géo) ===';
GO
:r migration_v3_geo_widen.sql

PRINT '=== ÉTAPE 5 : Migration v5 (localisations hiérarchiques) ===';
GO
:r migration_v5_locations.sql

PRINT '=== ÉTAPE 6 : Migration v4 + v6 + v7 (procédures stockées & longueurs codification) ===';
GO
:r migration_v4_stored_procedures.sql
:r migration_v6_fix_sp_create_immobilisation.sql
:r migration_v7_fix_codification_lengths.sql

PRINT '=== ÉTAPE 7 : Migration v8 (colonnes et contraintes backend) ===';
GO
:r migration_v8_backend_hardening.sql

PRINT '=== ÉTAPE 8 : Seed géographique A-D ===';
GO
:r seed_referentiels_part1_geo.sql

PRINT '=== ÉTAPE 9 : Seed géographique E-N ===';
GO
:r seed_referentiels_part2_geo.sql

PRINT '=== ÉTAPE 10 : Seed géographique R-Z et 1A-1M ===';
GO
:r seed_referentiels_part3_geo.sql

PRINT '=== ÉTAPE 11 : Seed natures + analytiques ===';
GO
:r seed_referentiels_part4_nature_analytic.sql

PRINT '=== INITIALISATION COMPLÈTE ===';
GO
