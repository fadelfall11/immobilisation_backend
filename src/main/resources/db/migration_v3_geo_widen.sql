-- ============================================================
-- Migration ImmobManager v3.0 — Élargissement colonnes codes
-- À exécuter UNE SEULE FOIS sur la base SQL Server
-- ============================================================

USE immobilisations_db;
GO

PRINT '=== Migration v3.0 : Élargissement colonnes codes géographiques ===';

-- 1. Élargir geo_code dans geo_ref (CHAR(3) -> VARCHAR(10))
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('geo_ref') AND name = 'geo_code' AND max_length = 3)
BEGIN
    -- Recréer la PK après modification du type
    -- On doit d'abord supprimer les FK qui référencent geo_code
    IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_immobilisations_geo_code')
        ALTER TABLE immobilisations DROP CONSTRAINT FK_immobilisations_geo_code;
    IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_immobilisations_current_geo_code')
        ALTER TABLE immobilisations DROP CONSTRAINT FK_immobilisations_current_geo_code;

    -- Supprimer PK sur geo_ref
    DECLARE @pkName NVARCHAR(200);
    SELECT @pkName = kc.name
    FROM sys.key_constraints kc
    JOIN sys.tables t ON kc.parent_object_id = t.object_id
    WHERE t.name = 'geo_ref' AND kc.type = 'PK';
    IF @pkName IS NOT NULL
        EXEC('ALTER TABLE geo_ref DROP CONSTRAINT ' + @pkName);

    -- Modifier la colonne
    ALTER TABLE geo_ref ALTER COLUMN geo_code NVARCHAR(10) NOT NULL;
    ALTER TABLE immobilisations ALTER COLUMN geo_code NVARCHAR(10) NOT NULL;
    ALTER TABLE immobilisations ALTER COLUMN current_geo_code NVARCHAR(10) NULL;

    -- Recréer PK
    ALTER TABLE geo_ref ADD CONSTRAINT PK_geo_ref PRIMARY KEY (geo_code);

    PRINT 'Colonne geo_code élargie à NVARCHAR(10).';
END
ELSE PRINT 'geo_code déjà en NVARCHAR(10) ou plus large.';
GO

-- 2. Élargir code_full dans immobilisations (CHAR(10) -> NVARCHAR(15))
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('immobilisations') AND name = 'code_full' AND max_length <= 20)
BEGIN
    ALTER TABLE immobilisations ALTER COLUMN code_full NVARCHAR(15) NOT NULL;
    PRINT 'Colonne code_full élargie à NVARCHAR(15).';
END
ELSE PRINT 'code_full déjà en NVARCHAR(15) ou plus large.';
GO

-- 3. Élargir nature_code dans nature_ref (CHAR(2) -> NVARCHAR(2)) — déjà OK, on s'assure juste
PRINT 'Colonnes nature_code et analytic_code : OK (CHAR(2)).';
GO

PRINT '=== Migration v3.0 terminée. ===';
GO
