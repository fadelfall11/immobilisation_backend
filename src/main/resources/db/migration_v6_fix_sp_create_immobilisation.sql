-- ============================================================
-- Migration corrective v6 : Alignement sp_create_immobilisation
-- Sans suppression ni altération des données existantes.
-- Aligne les 13 paramètres IN (@description, @location_id inclus)
-- et les 3 paramètres OUT avec ImmobilisationServiceImpl.java.
--
-- Règles de codification appliquées :
--   GEO        : 1 à 10 caractères  (NVARCHAR(10))
--   ANALYTIC   : exactement 2       (CHAR(2))
--   NATURE     : 1 ou 2 caractères  (règle métier, CHAR(2)/NVARCHAR(2))
--   SEQUENCE   : 3 chiffres         (000-999)
--   CODE_FULL  : max 17 caractères  (10 + 2 + 2 + 3)
--   BARCODE    : max 50 caractères  (préfixe 20 + '-' + code_full <= 38)
-- ============================================================
USE immobilisations_db;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- Garantir la présence de location_id si la migration v5 n'a pas encore été jouée
IF OBJECT_ID('immobilisations', 'U') IS NOT NULL
   AND COL_LENGTH('immobilisations', 'location_id') IS NULL
BEGIN
    ALTER TABLE immobilisations ADD location_id BIGINT NULL;
    PRINT 'Colonne location_id ajoutée à immobilisations.';
END
GO

-- Contrôle préalable explicite : la colonne immobilisations.etat
-- (créée par migration_v1, recréée par migration_v2 si absente)
-- est requise par l'INSERT de la procédure.
-- V6 DOIT être exécutée APRÈS migration_v2.sql.
-- AUCUNE création automatique : on arrête avec un message clair.
IF OBJECT_ID('immobilisations', 'U') IS NULL
   OR COL_LENGTH('immobilisations', 'etat') IS NULL
BEGIN
    DECLARE @etatMsg NVARCHAR(4000) =
        N'Migration v6 interrompue : la table immobilisations ou la colonne etat est absente. '
        + N'Verifiez que migration_v1_base_schema.sql et migration_v2.sql ont été exécutées au préalable. '
        + N'Aucune donnée n''a été modifiée.';
    THROW 50040, @etatMsg, 1;
END
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- Utilisation de CREATE OR ALTER pour préserver les permissions existantes (SQL Server 2016+)
CREATE OR ALTER PROCEDURE sp_create_immobilisation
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
    SET XACT_ABORT ON;

    -- Initialisation des paramètres OUTPUT à NULL (valeurs de retour en cas d'erreur)
    SET @out_id        = NULL;
    SET @out_code_full = NULL;
    SET @out_barcode   = NULL;

    DECLARE @sequence_num      INT;
    DECLARE @sequence_code     CHAR(3);
    DECLARE @code_full         NVARCHAR(17);
    DECLARE @barcode_value     NVARCHAR(50);
    DECLARE @barcode_candidate NVARCHAR(60);
    DECLARE @new_id            BIGINT;
    DECLARE @clean_prefix      NVARCHAR(20);
    DECLARE @err_msg           NVARCHAR(4000);

    -- ============================================================
    -- 0. Normalisation RÉELLE des paramètres (les valeurs nettoyées
    --    sont celles qui sont validées ET utilisées partout ensuite :
    --    verrou, séquence, code complet, code-barres et INSERT).
    -- ============================================================
    SET @geo_code      = NULLIF(LTRIM(RTRIM(@geo_code)),      N'');
    SET @analytic_code = NULLIF(LTRIM(RTRIM(@analytic_code)), N'');
    SET @nature_code   = NULLIF(LTRIM(RTRIM(@nature_code)),   N'');
    SET @libelle       = NULLIF(LTRIM(RTRIM(@libelle)),       N'');
    SET @methode_amort = NULLIF(LTRIM(RTRIM(@methode_amort)), N'');
    SET @clean_prefix  = NULLIF(LTRIM(RTRIM(@barcode_prefix)), N'');

    -- ============================================================
    -- 1. Validations strictes des longueurs et données obligatoires
    --    (hors transaction : aucune ressource à libérer)
    -- ============================================================
    IF @geo_code IS NULL OR LEN(@geo_code) NOT BETWEEN 1 AND 10
    BEGIN
        RAISERROR('Le code géographique est obligatoire et doit faire entre 1 et 10 caractères.', 16, 1);
        RETURN;
    END

    IF @analytic_code IS NULL OR LEN(@analytic_code) <> 2
    BEGIN
        RAISERROR('Le code analytique est obligatoire et doit faire exactement 2 caractères.', 16, 1);
        RETURN;
    END

    -- Règle métier : nature_code accepte 1 caractère (ex. 'P') ou 2 caractères (ex. '1A')
    IF @nature_code IS NULL OR LEN(@nature_code) NOT IN (1, 2)
    BEGIN
        RAISERROR('Le code nature est obligatoire et doit faire 1 ou 2 caractères.', 16, 1);
        RETURN;
    END

    IF @libelle IS NULL
    BEGIN
        RAISERROR('Le libellé est obligatoire.', 16, 1);
        RETURN;
    END

    IF @clean_prefix IS NOT NULL AND LEN(@clean_prefix) > 20
    BEGIN
        RAISERROR('Le préfixe du code-barres ne peut pas dépasser 20 caractères.', 16, 1);
        RETURN;
    END

    -- La colonne immobilisations.methode_amortissement est NVARCHAR(20) :
    -- on rejette explicitement plutôt que de tronquer silencieusement.
    IF @methode_amort IS NOT NULL AND LEN(@methode_amort) > 20
    BEGIN
        RAISERROR('La méthode d''amortissement ne peut pas dépasser 20 caractères.', 16, 1);
        RETURN;
    END

    IF @valeur < 0
    BEGIN
        RAISERROR('La valeur d''acquisition ne peut pas être négative.', 16, 1);
        RETURN;
    END

    IF @taux_amort < 0 OR @taux_amort > 100
    BEGIN
        RAISERROR('Le taux d''amortissement doit être compris entre 0 et 100.', 16, 1);
        RETURN;
    END

    -- ============================================================
    -- 2. Transaction + verrou applicatif déterministe
    -- ============================================================
    -- Ressource déterministe basée sur la combinaison de codification
    -- (basée sur les valeurs DÉJÀ normalisées).
    DECLARE @lock_res    NVARCHAR(255) = N'ImmoSeq_' + @geo_code + N'_' + @analytic_code + N'_' + @nature_code;
    DECLARE @lock_result INT;

    BEGIN TRY
        BEGIN TRANSACTION;

        -- Verrou exclusif rattaché à la transaction (relâché au COMMIT/ROLLBACK).
        -- Timeout 10 s : laisse le temps à une création concurrente du même
        -- couple geo/analytic/nature de se terminer sans faux échec.
        EXEC @lock_result = sp_getapplock
            @Resource   = @lock_res,
            @LockMode   = 'Exclusive',
            @LockOwner  = 'Transaction',
            @LockTimeout = 10000;

        -- Gestion explicite de TOUS les codes de retour négatifs / non nuls
        IF @lock_result <> 0
        BEGIN
            SET @err_msg = CASE @lock_result
                WHEN  1     THEN N'Délai d''attente dépassé (timeout) lors de la génération de la séquence unique.'
                WHEN  2     THEN N'La demande de verrou a été annulée.'
                WHEN  3     THEN N'La transaction a été choisie comme victime d''un deadlock.'
                WHEN -1     THEN N'Erreur générale lors de l''acquisition du verrou (code -1).'
                WHEN -2     THEN N'Erreur de temporisation du verrou (code -2).'
                WHEN -3     THEN N'Erreur de deadlock sur le verrou (code -3).'
                WHEN -999   THEN N'Erreur de paramétrage de sp_getapplock (code -999).'
                ELSE N'Erreur inattendue de sp_getapplock (code ' + CAST(@lock_result AS NVARCHAR(10)) + N').'
            END;
            -- THROW dans le TRY : intercepté par le CATCH -> ROLLBACK -> renvoyé au client
            THROW 50010, @err_msg, 1;
        END

        -- ============================================================
        -- 3. Valider la localisation (ROOM active)
        -- ============================================================
        IF @location_id IS NOT NULL
        BEGIN
            IF OBJECT_ID('asset_locations', 'U') IS NULL
            BEGIN
                THROW 50011, N'La table asset_locations est introuvable : migration v5 non appliquée.', 1;
            END

            IF NOT EXISTS (
                SELECT 1 FROM asset_locations
                WHERE id = @location_id AND deleted_at IS NULL AND location_type = 'ROOM'
            )
            BEGIN
                THROW 50011, N'Localisation introuvable, supprimée ou non de type ROOM.', 1;
            END
        END

        -- ============================================================
        -- 4. Valider le fournisseur
        --    fournisseurs.PK réelle = colonne [id] INT IDENTITY
        -- ============================================================
        IF @fournisseur_id IS NOT NULL
        BEGIN
            IF OBJECT_ID('fournisseurs', 'U') IS NULL
            BEGIN
                THROW 50012, N'La table fournisseurs est introuvable : schéma de base incomplet.', 1;
            END

            IF NOT EXISTS (SELECT 1 FROM fournisseurs WHERE id = @fournisseur_id)
            BEGIN
                THROW 50012, N'Fournisseur introuvable dans le référentiel.', 1;
            END
        END

        -- ============================================================
        -- 5. Calculer la séquence
        --    AUCUN filtre sur deleted_at : les immobilisations
        --    supprimées logiquement continuent de réserver leur
        --    numéro (cohérent avec l'index UNIQUE sur code_full).
        -- ============================================================
        SELECT @sequence_num = ISNULL(MAX(TRY_CAST(sequence_code AS INT)), 0) + 1
        FROM immobilisations WITH (UPDLOCK, HOLDLOCK)
        WHERE geo_code      = @geo_code
          AND analytic_code = @analytic_code
          AND nature_code   = @nature_code;

        IF @sequence_num > 999
        BEGIN
            THROW 50013, N'Limite de 999 séquences atteinte pour cette combinaison de codification.', 1;
        END

        SET @sequence_code = RIGHT('000' + CAST(@sequence_num AS NVARCHAR(10)), 3);

        -- ============================================================
        -- 6. Génération du code complet (max 17 : 10+2+2+3)
        -- ============================================================
        SET @code_full = @geo_code + @analytic_code + @nature_code + @sequence_code;

        IF LEN(@code_full) > 17
        BEGIN
            SET @err_msg = N'Le code complet généré dépasse 17 caractères : ''' + @code_full + N'''';
            THROW 50014, @err_msg, 1;
        END

        -- Vérification d'unicité métier (inclut les soft-deleted)
        IF EXISTS (SELECT 1 FROM immobilisations WHERE code_full = @code_full)
        BEGIN
            SET @err_msg = N'Le code complet généré ' + @code_full + N' existe déjà dans la base.';
            THROW 50015, @err_msg, 1;
        END

        -- ============================================================
        -- 7. Génération du code-barres (max 50) SANS troncature
        --    On construit d'abord dans une variable large, on vérifie
        --    la longueur, puis on affecte à la variable NVARCHAR(50).
        --    Longueur max possible : 20 (préfixe) + 1 ('-') + 17 = 38.
        -- ============================================================
        IF @clean_prefix IS NOT NULL
            SET @barcode_candidate = @clean_prefix + '-' + @code_full;
        ELSE
            SET @barcode_candidate = 'BC-' + @code_full;

        IF LEN(@barcode_candidate) > 50
        BEGIN
            SET @err_msg = N'Le code-barres généré dépasse la capacité de 50 caractères (longueur calculée : '
                         + CAST(LEN(@barcode_candidate) AS NVARCHAR(10)) + N').';
            THROW 50016, @err_msg, 1;
        END

        SET @barcode_value = @barcode_candidate;

        -- Vérification d'unicité du code-barres (inclut les soft-deleted)
        IF EXISTS (SELECT 1 FROM immobilisations WHERE barcode_value = @barcode_value)
        BEGIN
            SET @err_msg = N'Le code-barres ' + @barcode_value + N' est déjà utilisé par une autre immobilisation.';
            THROW 50017, @err_msg, 1;
        END

        -- ============================================================
        -- 8. Insertion sécurisée
        -- ============================================================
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

        SET @new_id = CAST(SCOPE_IDENTITY() AS BIGINT);

        -- ============================================================
        -- 9. Retour des paramètres OUT
        -- ============================================================
        SET @out_id        = @new_id;
        SET @out_code_full = @code_full;
        SET @out_barcode   = @barcode_value;

        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH
END;
GO

-- Vérification finale : si la colonne etat est toujours absente
-- (suite exécutée malgré l'erreur du contrôle préalable),
-- on signale l'échec au lieu d'afficher un faux succès.
IF OBJECT_ID('immobilisations', 'U') IS NULL
   OR COL_LENGTH('immobilisations', 'etat') IS NULL
BEGIN
    RAISERROR('Migration v6 incomplète : la colonne immobilisations.etat est absente. Exécutez migration_v1 puis migration_v2 avant v6.', 16, 1);
    RETURN;
END

PRINT 'Migration corrective v6 (sp_create_immobilisation) finalisée avec succès.';
GO
