-- ============================================================
-- Migration utilisateurs (idempotente)
-- Ajoute les colonnes d'authentification si manquantes et insère
-- les contraintes nécessaires à l'authentification.
-- ============================================================
USE immobilisations_db;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF OBJECT_ID('utilisateurs', 'U') IS NOT NULL
BEGIN
    IF COL_LENGTH('utilisateurs', 'username') IS NULL
        ALTER TABLE utilisateurs ADD username NVARCHAR(100) NULL;

    IF COL_LENGTH('utilisateurs', 'prenom') IS NULL
        ALTER TABLE utilisateurs ADD prenom NVARCHAR(200) NULL;

    IF COL_LENGTH('utilisateurs', 'mot_passe') IS NULL
        ALTER TABLE utilisateurs ADD mot_passe NVARCHAR(MAX) NULL;

    IF COL_LENGTH('utilisateurs', 'actif') IS NULL
        ALTER TABLE utilisateurs ADD actif BIT NOT NULL DEFAULT 1;

    IF COL_LENGTH('utilisateurs', 'dernier_login') IS NULL
        ALTER TABLE utilisateurs ADD dernier_login DATETIME2 NULL;
END
GO

IF OBJECT_ID('utilisateurs', 'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.indexes
       WHERE name = 'idx_utilisateurs_email' AND object_id = OBJECT_ID('utilisateurs')
   )
BEGIN
    CREATE INDEX idx_utilisateurs_email ON utilisateurs(email) WHERE actif = 1;
END
GO

