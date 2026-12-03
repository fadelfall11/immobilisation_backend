-- ============================================================
-- Migration ImmobManager v5.0 — Gestion hiérarchique des localisations
-- À exécuter UNE SEULE FOIS sur la base SQL Server
-- ============================================================

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'asset_locations')
BEGIN
    CREATE TABLE asset_locations (
        id            BIGINT IDENTITY(1,1) PRIMARY KEY,
        code          NVARCHAR(50) NOT NULL,
        label         NVARCHAR(160) NOT NULL,
        location_type NVARCHAR(20) NOT NULL,
        parent_id     BIGINT NULL REFERENCES asset_locations(id),
        geo_code      NVARCHAR(10) NOT NULL,
        sort_order    INT NOT NULL DEFAULT 0,
        created_by    INT NULL,
        created_at    DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        updated_by    INT NULL,
        updated_at    DATETIME2 NULL,
        deleted_by    INT NULL,
        deleted_at    DATETIME2 NULL,
        CONSTRAINT uq_asset_locations_code UNIQUE (code),
        CONSTRAINT ck_asset_locations_type CHECK (location_type IN ('SITE', 'BUILDING', 'FLOOR', 'ROOM'))
    );

    CREATE INDEX ix_asset_locations_parent_id ON asset_locations(parent_id);
    CREATE INDEX ix_asset_locations_geo_code ON asset_locations(geo_code);
    PRINT 'Table asset_locations créée.';
END
ELSE PRINT 'Table asset_locations déjà existante.';

IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('immobilisations') AND name = 'location_id'
)
BEGIN
    ALTER TABLE immobilisations ADD location_id BIGINT NULL;
    PRINT 'Colonne location_id ajoutée à immobilisations.';
END
ELSE PRINT 'Colonne location_id déjà présente.';

IF NOT EXISTS (
    SELECT 1
    FROM sys.foreign_keys
    WHERE name = 'fk_immobilisations_location'
)
BEGIN
    ALTER TABLE immobilisations
        ADD CONSTRAINT fk_immobilisations_location
        FOREIGN KEY (location_id) REFERENCES asset_locations(id);
    PRINT 'Clé étrangère fk_immobilisations_location créée.';
END
ELSE PRINT 'Clé étrangère fk_immobilisations_location déjà présente.';

PRINT '============================================================';
PRINT 'Migration ImmobManager v5.0 terminée avec succès.';
PRINT '============================================================';
