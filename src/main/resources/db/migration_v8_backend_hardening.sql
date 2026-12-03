USE immobilisations_db;
GO

SET XACT_ABORT ON;
GO

BEGIN TRANSACTION;

IF COL_LENGTH('dbo.immobilisations', 'total_unites_oeuvre') IS NULL
    ALTER TABLE dbo.immobilisations ADD total_unites_oeuvre BIGINT NULL;

IF COL_LENGTH('dbo.plans_amortissement', 'unites_oeuvre') IS NULL
    ALTER TABLE dbo.plans_amortissement ADD unites_oeuvre BIGINT NULL;

IF OBJECT_ID('dbo.cessions', 'U') IS NOT NULL
   AND EXISTS (
       SELECT 1
         FROM dbo.cessions
        GROUP BY immobilisation_id
       HAVING COUNT(*) > 1
   )
BEGIN
    THROW 50061, N'Migration v8 interrompue : plusieurs cessions existent pour une immobilisation. Résolvez les doublons avant de relancer.', 1;
END

IF OBJECT_ID('dbo.cessions', 'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID('dbo.cessions')
          AND name = 'uq_cessions_immobilisation'
   )
    CREATE UNIQUE INDEX uq_cessions_immobilisation
        ON dbo.cessions(immobilisation_id);

IF OBJECT_ID('dbo.amortissements', 'U') IS NOT NULL
   AND EXISTS (
       SELECT 1
         FROM dbo.amortissements
        WHERE periode IS NOT NULL
        GROUP BY immobilisation_id, periode
       HAVING COUNT(*) > 1
   )
BEGIN
    THROW 50062, N'Migration v8 interrompue : plusieurs amortissements manuels existent pour la même période et immobilisation. Résolvez les doublons avant de relancer.', 1;
END

IF OBJECT_ID('dbo.amortissements', 'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID('dbo.amortissements')
          AND name = 'uq_amortissements_immo_periode'
   )
    CREATE UNIQUE INDEX uq_amortissements_immo_periode
        ON dbo.amortissements(immobilisation_id, periode)
        WHERE periode IS NOT NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
     WHERE object_id = OBJECT_ID('dbo.inventaire_lignes')
       AND name = 'ix_inventaire_lignes_session_present'
)
    CREATE INDEX ix_inventaire_lignes_session_present
        ON dbo.inventaire_lignes(session_id, present);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
     WHERE object_id = OBJECT_ID('dbo.immobilisations')
       AND name = 'ix_immobilisations_deleted_location'
)
    CREATE INDEX ix_immobilisations_deleted_location
        ON dbo.immobilisations(deleted_at, location_id)
        INCLUDE (etat);

IF OBJECT_ID('dbo.utilisateurs', 'U') IS NOT NULL
    UPDATE dbo.utilisateurs
       SET actif = 0
     WHERE (email = 'admin@example.com' AND username = 'admin')
        OR (email = 'user@example.com' AND username = 'user');

COMMIT TRANSACTION;
GO
