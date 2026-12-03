-- ============================================================
-- Migration v1 : Création idempotente de la base et du schéma initial
-- À exécuter avant migration_utilisateurs, v2, v3, v4, v5, v6, v7
-- ============================================================
IF DB_ID('immobilisations_db') IS NULL
BEGIN
    CREATE DATABASE immobilisations_db;
    PRINT 'Base de données immobilisations_db créée.';
END
GO

USE immobilisations_db;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- 1. Référentiel géographique
IF OBJECT_ID('geo_ref', 'U') IS NULL
BEGIN
    CREATE TABLE geo_ref (
        geo_code   NVARCHAR(10)  NOT NULL PRIMARY KEY,
        libelle    NVARCHAR(200) NOT NULL,
        created_at DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 2. Référentiel analytique
IF OBJECT_ID('analytic_ref', 'U') IS NULL
BEGIN
    CREATE TABLE analytic_ref (
        analytic_code CHAR(2)       NOT NULL PRIMARY KEY,
        libelle       NVARCHAR(200) NOT NULL,
        created_at    DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 3. Référentiel nature comptable
IF OBJECT_ID('nature_ref', 'U') IS NULL
BEGIN
    CREATE TABLE nature_ref (
        nature_code CHAR(2)       NOT NULL PRIMARY KEY,
        libelle     NVARCHAR(200) NOT NULL,
        created_at  DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 4. Fournisseurs
IF OBJECT_ID('fournisseurs', 'U') IS NULL
BEGIN
    CREATE TABLE fournisseurs (
        id           INT           IDENTITY(1,1) PRIMARY KEY,
        nom          NVARCHAR(150) NOT NULL,
        adresse      NVARCHAR(255) NULL,
        email        NVARCHAR(100) NULL,
        telephone    NVARCHAR(20)  NULL,
        contact_name NVARCHAR(100) NULL,
        created_at   DATETIME2     NOT NULL DEFAULT SYSUTCDATETIME(),
        created_by   INT           NOT NULL,
        updated_at   DATETIME2     NULL,
        updated_by   INT           NULL
    );
END
GO

-- 5. Utilisateurs
IF OBJECT_ID('utilisateurs', 'U') IS NULL
BEGIN
    CREATE TABLE utilisateurs (
        id            INT           IDENTITY(1,1) PRIMARY KEY,
        username      NVARCHAR(100) NOT NULL UNIQUE,
        nom           NVARCHAR(200) NULL,
        prenom        NVARCHAR(200) NULL,
        email         NVARCHAR(200) NULL UNIQUE,
        mot_passe     NVARCHAR(MAX) NULL,
        role          NVARCHAR(50)  NULL,
        actif         BIT           NOT NULL DEFAULT 1,
        dernier_login DATETIME2     NULL,
        created_at    DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 6. Immobilisations
IF OBJECT_ID('immobilisations', 'U') IS NULL
BEGIN
    CREATE TABLE immobilisations (
        id                    BIGINT        IDENTITY(1,1) PRIMARY KEY,
        code_full             NVARCHAR(17)  NOT NULL UNIQUE,
        geo_code              NVARCHAR(10)  NOT NULL,
        analytic_code         CHAR(2)       NOT NULL,
        nature_code           CHAR(2)       NOT NULL,
        sequence_code         CHAR(3)       NOT NULL,
        barcode_value         VARCHAR(50)   NULL UNIQUE,
        current_geo_code      NVARCHAR(10)  NULL,
        location_id           BIGINT        NULL,
        libelle               NVARCHAR(255) NULL,
        etat                  NVARCHAR(50)  DEFAULT 'EN_SERVICE',
        description           NVARCHAR(MAX) NULL,
        date_acquisition      DATE          NULL,
        valeur                DECIMAL(18,2) NULL,
        taux_amortissement    DECIMAL(5,2)  NULL,
        methode_amortissement NVARCHAR(20)  NULL,
        fournisseur_id        INT           NULL REFERENCES fournisseurs(id),
        created_by            INT           NULL,
        created_at            DATETIME2     DEFAULT SYSUTCDATETIME(),
        updated_by            INT           NULL,
        updated_at            DATETIME2     NULL,
        deleted_at            DATETIME2     NULL,
        deleted_by            INT           NULL
    );
END
GO

-- 7. Mouvements
IF OBJECT_ID('mouvements', 'U') IS NULL
BEGIN
    CREATE TABLE mouvements (
        id                BIGINT         IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT         NOT NULL REFERENCES immobilisations(id),
        type_mouvement    NVARCHAR(50)   NOT NULL,
        date_mouvement    DATETIME2      NOT NULL DEFAULT SYSUTCDATETIME(),
        origine_geo       NVARCHAR(10)   NULL,
        destination_geo   NVARCHAR(10)   NULL,
        commentaire       NVARCHAR(1000) NULL,
        created_by        INT            NULL,
        created_at        DATETIME2      DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 8. Amortissements périodiques
IF OBJECT_ID('amortissements', 'U') IS NULL
BEGIN
    CREATE TABLE amortissements (
        id                BIGINT        IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT        NOT NULL REFERENCES immobilisations(id),
        date_calcul       DATE          NOT NULL,
        montant_amorti    DECIMAL(18,2) NOT NULL,
        valeur_nette      DECIMAL(18,2) NULL,
        periode           CHAR(7)       NULL,
        created_at        DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 9. Maintenance
IF OBJECT_ID('maintenance', 'U') IS NULL
BEGIN
    CREATE TABLE maintenance (
        id                BIGINT         IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT         NOT NULL REFERENCES immobilisations(id),
        type_maintenance  NVARCHAR(50)   NULL,
        date_intervention DATE           NULL,
        prestataire       NVARCHAR(200)  NULL,
        cout              DECIMAL(18,2)  NULL,
        commentaire       NVARCHAR(1000) NULL,
        created_by        INT            NULL,
        created_at        DATETIME2      DEFAULT SYSUTCDATETIME()
    );
END
GO

-- 10. Journaux d'audit
IF OBJECT_ID('audit_logs', 'U') IS NULL
BEGIN
    CREATE TABLE audit_logs (
        id         BIGINT        IDENTITY(1,1) PRIMARY KEY,
        table_name NVARCHAR(128) NULL,
        record_id  NVARCHAR(128) NULL,
        action     NVARCHAR(50)  NULL,
        changed_by INT           NULL,
        changed_at DATETIME2     DEFAULT SYSUTCDATETIME(),
        details    NVARCHAR(MAX) NULL
    );
END
GO

-- 11. Documents liés aux immobilisations
IF OBJECT_ID('immob_documents', 'U') IS NULL
BEGIN
    CREATE TABLE immob_documents (
        id                BIGINT        IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT        NOT NULL REFERENCES immobilisations(id),
        chemin_fichier    NVARCHAR(500) NOT NULL,
        type_document     NVARCHAR(50)  NULL,
        uploaded_by       INT           NULL,
        uploaded_at       DATETIME2     DEFAULT SYSUTCDATETIME()
    );
END
GO

PRINT 'Migration v1 (schéma de base) vérifiée/appliquée avec succès.';
GO
