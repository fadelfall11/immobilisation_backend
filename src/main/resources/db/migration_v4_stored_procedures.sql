-- ============================================================
-- SCRIPT COMPLET : Mise à jour Stored Procedure sp_create_immobilisation
-- Compatible avec geo_code NVARCHAR(10) et code_full NVARCHAR(17)
-- ============================================================
USE immobilisations_db;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- Garantir la présence de location_id si v5 n'a pas encore été exécutée
IF OBJECT_ID('immobilisations', 'U') IS NOT NULL
   AND COL_LENGTH('immobilisations', 'location_id') IS NULL
BEGIN
    ALTER TABLE immobilisations ADD location_id BIGINT NULL;
END
GO

-- Supprimer et recréer la stored procedure avec les bons types
IF OBJECT_ID('sp_create_immobilisation', 'P') IS NOT NULL
    DROP PROCEDURE sp_create_immobilisation;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

CREATE PROCEDURE sp_create_immobilisation
    @geo_code         NVARCHAR(10),
    @analytic_code    CHAR(2),
    @nature_code      NVARCHAR(2),
    @libelle          NVARCHAR(255),
    @date_acquisition DATE           = NULL,
    @valeur           DECIMAL(18,2)  = NULL,
    @taux_amort       DECIMAL(5,2)   = NULL,
    @methode_amort    NVARCHAR(20)   = 'LINEAIRE',
    @fournisseur_id   INT            = NULL,
    @description      NVARCHAR(MAX)  = NULL,
    @location_id      BIGINT         = NULL,
    @created_by       INT            = 1,
    @barcode_prefix   NVARCHAR(20)   = NULL,
    @out_id           BIGINT         OUTPUT,
    @out_code_full    NVARCHAR(17)   OUTPUT,
    @out_barcode      NVARCHAR(50)   OUTPUT
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @sequence_num   INT;
    DECLARE @sequence_code  CHAR(3);
    DECLARE @code_full      NVARCHAR(17);
    DECLARE @barcode_value  NVARCHAR(50);
    DECLARE @new_id         BIGINT;
    DECLARE @clean_prefix   NVARCHAR(20);

    -- 0. Valider la localisation si fournie (doit être active et de type ROOM)
    IF @location_id IS NOT NULL
    BEGIN
        IF NOT EXISTS (
            SELECT 1
            FROM asset_locations
            WHERE id = @location_id
              AND deleted_at IS NULL
              AND location_type = 'ROOM'
        )
        BEGIN
            RAISERROR('Localisation introuvable ou non de type ROOM.', 16, 1);
            RETURN;
        END
    END

    -- 1. Calculer la prochaine séquence pour cette combinaison geo+analytic+nature
    --    (inclut les lignes soft-deleted pour éviter toute collision avec l'index UNIQUE sur code_full)
    SELECT @sequence_num = ISNULL(MAX(TRY_CAST(sequence_code AS INT)), 0) + 1
    FROM immobilisations WITH (UPDLOCK, HOLDLOCK)
    WHERE geo_code      = @geo_code
      AND analytic_code = @analytic_code
      AND nature_code   = @nature_code;

    IF @sequence_num > 999
    BEGIN
        RAISERROR('Limite de 999 séquences atteinte pour cette combinaison geo/analytic/nature.', 16, 1);
        RETURN;
    END

    SET @sequence_code = RIGHT('000' + CAST(@sequence_num AS NVARCHAR(10)), 3);

    -- 2. Construire le code complet : [GEO][ANALYTIC][NATURE][SEQ]
    SET @code_full = @geo_code + @analytic_code + @nature_code + @sequence_code;

    -- 3. Vérifier unicité du code_full
    IF EXISTS (SELECT 1 FROM immobilisations WHERE code_full = @code_full)
    BEGIN
        RAISERROR('Le code complet %s existe déjà.', 16, 1, @code_full);
        RETURN;
    END

    -- 4. Construire le barcode (préfixe max 20 chars + '-' + code_full <= 50 chars)
    SET @clean_prefix = NULLIF(LTRIM(RTRIM(@barcode_prefix)), '');
    IF @clean_prefix IS NOT NULL
        SET @barcode_value = LEFT(@clean_prefix + '-' + @code_full, 50);
    ELSE
        SET @barcode_value = LEFT('BC-' + @code_full, 50);

    IF EXISTS (SELECT 1 FROM immobilisations WHERE barcode_value = @barcode_value)
    BEGIN
        RAISERROR('Le code-barres %s existe déjà.', 16, 1, @barcode_value);
        RETURN;
    END

    -- 5. Insérer l'immobilisation
    INSERT INTO immobilisations (
        code_full, geo_code, analytic_code, nature_code, sequence_code,
        barcode_value, current_geo_code, location_id,
        libelle, etat, description,
        date_acquisition, valeur, taux_amortissement, methode_amortissement,
        fournisseur_id, created_by, created_at
    )
    VALUES (
        @code_full, @geo_code, @analytic_code, @nature_code, @sequence_code,
        @barcode_value, @geo_code, @location_id,
        @libelle, 'EN_SERVICE', @description,
        @date_acquisition, @valeur, @taux_amort, @methode_amort,
        @fournisseur_id, @created_by, SYSUTCDATETIME()
    );

    SET @new_id = SCOPE_IDENTITY();

    -- 6. Retourner les valeurs
    SET @out_id        = @new_id;
    SET @out_code_full = @code_full;
    SET @out_barcode   = @barcode_value;

    PRINT 'Immobilisation créée : ' + @code_full + ' (id=' + CAST(@new_id AS NVARCHAR(20)) + ')';
END;
GO

PRINT 'Stored procedure sp_create_immobilisation mise à jour avec succès.';
GO

-- ============================================================
-- Stored procedure de suppression (soft delete)
-- ============================================================
IF OBJECT_ID('sp_delete_immobilisation', 'P') IS NOT NULL
    DROP PROCEDURE sp_delete_immobilisation;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

CREATE PROCEDURE sp_delete_immobilisation
    @id         BIGINT,
    @deleted_by INT
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE immobilisations
    SET deleted_at = SYSUTCDATETIME(),
        deleted_by = @deleted_by
    WHERE id = @id
      AND deleted_at IS NULL;

    IF @@ROWCOUNT = 0
        RAISERROR('Immobilisation introuvable ou déjà supprimée : id=%I64d', 16, 1, @id);

    PRINT 'Immobilisation supprimée (soft delete) : id=' + CAST(@id AS NVARCHAR);
END;
GO

PRINT 'Stored procedure sp_delete_immobilisation mise à jour avec succès.';
GO
