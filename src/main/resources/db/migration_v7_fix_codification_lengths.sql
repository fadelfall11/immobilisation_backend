-- ============================================================
-- Migration corrective v7 : Harmonisation des longueurs de codification
--   - CRIT-02 : mouvements.origine_geo et destination_geo -> NVARCHAR(10)
--   - CRIT-03 : immobilisations.code_full -> NVARCHAR(17)
--   - Procédure sp_create_immobilisation -> @code_full / @out_code_full NVARCHAR(17)
--              (définition STRICTEMENT IDENTIQUE à migration_v6)
--
-- Principes :
--   - Non destructive (aucune suppression de ligne, table ou reset d'IDENTITY)
--   - Vérification des longueurs des données existantes avant modification
--   - Audit COMPLET des dépendances AVANT toute modification :
--       PK, FK (2 sens), UNIQUE, index simples/composites/filtrés,
--       DEFAULT, CHECK, colonnes calculées, index XML/spatial/
--       columnstore/hypothétiques, partitionnement, compression,
--       filegroups, options de verrouillage.
--   - Si une propriété ne peut pas être capturée et restaurée
--     fidèlement -> la migration S'ARRÊTE avant toute modification
--     avec un message explicite (jamais de perte silencieuse).
--   - CRIT-02 et CRIT-03 sont exécutés dans UNE SEULE transaction :
--     échec partiel impossible (rollback global).
--   - Idempotente (ré-exécutable sans erreur ni dégradation).
--
-- ORDRE D'EXÉCUTION : après migration_v6 (la procédure est recréée
-- ici à l'identique ; exécuter v6 puis v7, ou v7 seul suffit pour
-- la procédure mais v6 reste requis si v7 est partiellement
-- déjà appliquée).
--
-- EXÉCUTION : requiert sqlcmd ou le mode SQLCMD (SSMS/VS) à cause de
-- la directive :ON ERROR EXIT, qui garantit qu'un échec à n'importe
-- quelle étape arrête TOUT le script (pas de fausse réussite, pas de
-- modification de la procédure après un échec CRIT-02/CRIT-03).
-- ============================================================
:ON ERROR EXIT
USE immobilisations_db;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

-- ============================================================
-- ÉTAPE A — Pré-vérifications bloquantes (lecture seule)
-- Toute anomalie => THROW => arrêt du batch AVANT modification.
-- ============================================================

-- A.1 Existence des tables et des colonnes cibles
DECLARE @missingObjs TABLE (obj_desc NVARCHAR(300) NOT NULL);

IF OBJECT_ID('dbo.mouvements', 'U') IS NULL
    INSERT INTO @missingObjs VALUES (N'table dbo.mouvements');
IF OBJECT_ID('dbo.immobilisations', 'U') IS NULL
    INSERT INTO @missingObjs VALUES (N'table dbo.immobilisations');

IF OBJECT_ID('dbo.mouvements', 'U') IS NOT NULL
BEGIN
    IF COL_LENGTH('dbo.mouvements', 'origine_geo') IS NULL
        INSERT INTO @missingObjs VALUES (N'colonne dbo.mouvements.origine_geo');
    IF COL_LENGTH('dbo.mouvements', 'destination_geo') IS NULL
        INSERT INTO @missingObjs VALUES (N'colonne dbo.mouvements.destination_geo');
END

IF OBJECT_ID('dbo.immobilisations', 'U') IS NOT NULL
   AND COL_LENGTH('dbo.immobilisations', 'code_full') IS NULL
    INSERT INTO @missingObjs VALUES (N'colonne dbo.immobilisations.code_full');

IF EXISTS (SELECT 1 FROM @missingObjs)
BEGIN
    DECLARE @missMsg NVARCHAR(4000) =
        N'Migration v7 interrompue : objet(s) absent(s) de la base : ' +
        STUFF((SELECT N', ' + obj_desc FROM @missingObjs FOR XML PATH(''), TYPE).value('.', 'NVARCHAR(MAX)'), 1, 2, N'');
    THROW 50020, @missMsg, 1;
END

-- A.2 Longueurs maximales des données existantes
--     (LEAST trick : ' ' -> '_' pour que LEN() compte aussi les
--      espaces en queue, qui seraient du padding CHAR-like)
DECLARE @maxOrigLen INT = 0;
DECLARE @maxDestLen INT = 0;
DECLARE @maxCodeLen INT = 0;

SELECT @maxOrigLen = ISNULL(MAX(LEN(REPLACE(origine_geo, ' ', N'_'))), 0)
FROM dbo.mouvements WHERE origine_geo IS NOT NULL;

SELECT @maxDestLen = ISNULL(MAX(LEN(REPLACE(destination_geo, ' ', N'_'))), 0)
FROM dbo.mouvements WHERE destination_geo IS NOT NULL;

SELECT @maxCodeLen = ISNULL(MAX(LEN(REPLACE(code_full, ' ', N'_'))), 0)
FROM dbo.immobilisations WHERE code_full IS NOT NULL;

IF @maxOrigLen > 10 OR @maxDestLen > 10
BEGIN
    DECLARE @geoMsg NVARCHAR(4000) =
        N'Migration v7 interrompue : valeurs existantes trop longues pour NVARCHAR(10) '
        + N'(origine_geo max=' + CAST(@maxOrigLen AS NVARCHAR(10))
        + N', destination_geo max=' + CAST(@maxDestLen AS NVARCHAR(10)) + N'). '
        + N'Aucune donnée n''a été tronquée ni supprimée.';
    THROW 50021, @geoMsg, 1;
END

IF @maxCodeLen > 17
BEGIN
    DECLARE @codeMsg NVARCHAR(4000) =
        N'Migration v7 interrompue : certaines valeurs de immobilisations.code_full '
        + N'dépassent 17 caractères (max détecté=' + CAST(@maxCodeLen AS NVARCHAR(10)) + N'). '
        + N'Aucune donnée n''a été tronquée ni supprimée.';
    THROW 50022, @codeMsg, 1;
END

-- A.3 Colonnes cibles : état actuel et besoin réel de ALTER
DECLARE @cols TABLE (
    object_id      INT          NOT NULL,
    column_id      INT          NOT NULL,
    schema_name    SYSNAME      NOT NULL,
    object_name    SYSNAME      NOT NULL,
    column_name    SYSNAME      NOT NULL,
    need_alter     BIT          NOT NULL,
    is_nullable    BIT          NOT NULL,
    collation_name SYSNAME      NULL,
    target_len     INT          NOT NULL
);

INSERT INTO @cols (object_id, column_id, schema_name, object_name, column_name,
                   need_alter, is_nullable, collation_name, target_len)
SELECT c.object_id, c.column_id,
       OBJECT_SCHEMA_NAME(c.object_id), OBJECT_NAME(c.object_id), c.name,
       CASE WHEN TYPE_NAME(c.system_type_id) = 'nvarchar'
              AND c.max_length >= tg.target_len * 2
            THEN 0 ELSE 1 END,
       c.is_nullable, c.collation_name, tg.target_len
FROM sys.columns c
JOIN (VALUES
    (N'dbo.mouvements',      N'origine_geo',      10),
    (N'dbo.mouvements',      N'destination_geo',  10),
    (N'dbo.immobilisations', N'code_full',        17)
) AS tg(schema_obj, col_name, target_len)
  ON c.object_id = OBJECT_ID(tg.schema_obj)
 AND c.name      = tg.col_name;

-- A.4 Si aucune colonne n'a besoin d'être modifiée : rien à modifier.
-- RETURN interrompt UNIQUEMENT ce batch (étapes A à C) : les batches
-- suivants (D : vérification, E : garde-fous + procédure) s'exécutent
-- normalement et sont protégés par les portails de colonnes.
IF NOT EXISTS (SELECT 1 FROM @cols WHERE need_alter = 1)
BEGIN
    PRINT 'Migration v7 : mouvements.origine_geo/destination_geo et immobilisations.code_full sont déjà conformes. Aucune modification de schéma nécessaire.';
    RETURN;
END

-- ============================================================
-- ÉTAPE B — Audit des dépendances (uniquement si ALTER requis)
-- ============================================================

-- B.1 Capture exhaustive des index/contraintes touchant les
--     colonnes à modifier : PK incluses (contrairement à
--     l'ancienne version qui les excluait via is_primary_key = 0).
DECLARE @idx TABLE (
    object_id            INT           NOT NULL,
    index_id             INT           NOT NULL,
    schema_name          SYSNAME       NOT NULL,
    object_name          SYSNAME       NOT NULL,
    index_name           SYSNAME       NOT NULL,
    is_primary_key       BIT           NOT NULL,
    is_unique            BIT           NOT NULL,
    is_unique_constraint BIT           NOT NULL,
    type_desc            NVARCHAR(60)  NOT NULL,
    is_disabled          BIT           NOT NULL,
    key_cols             NVARCHAR(MAX) NULL,
    include_cols         NVARCHAR(MAX) NULL,
    filter_def           NVARCHAR(MAX) NULL,
    fill_factor          INT           NOT NULL,
    is_padded            BIT           NOT NULL,
    ignore_dup_key       BIT           NOT NULL,
    allow_row_locks      BIT           NOT NULL,
    allow_page_locks     BIT           NOT NULL,
    optimize_seq_key     BIT           NOT NULL,
    no_recompute         BIT           NOT NULL,
    data_compression     NVARCHAR(60)  NULL,
    data_space_name      SYSNAME       NULL,
    data_space_type      CHAR(2)       NULL,
    mixed_compression    BIT           NOT NULL
);

INSERT INTO @idx (object_id, index_id, schema_name, object_name, index_name,
                  is_primary_key, is_unique, is_unique_constraint, type_desc, is_disabled,
                  key_cols, include_cols, filter_def,
                  fill_factor, is_padded, ignore_dup_key, allow_row_locks, allow_page_locks,
                  optimize_seq_key, no_recompute, data_compression, data_space_name, data_space_type,
                  mixed_compression)
SELECT i.object_id, i.index_id,
       SCHEMA_NAME(o.schema_id), o.name, i.name,
       i.is_primary_key, i.is_unique, i.is_unique_constraint, i.type_desc, i.is_disabled,
       STUFF((SELECT ', ' + QUOTENAME(c2.name) + CASE WHEN ic2.is_descending_key = 1 THEN ' DESC' ELSE ' ASC' END
              FROM sys.index_columns ic2
              JOIN sys.columns c2 ON c2.object_id = ic2.object_id AND c2.column_id = ic2.column_id
              WHERE ic2.object_id = i.object_id AND ic2.index_id = i.index_id
                AND ic2.is_included_column = 0
              ORDER BY ic2.key_ordinal
              FOR XML PATH(''), TYPE).value('.', 'NVARCHAR(MAX)'), 1, 2, N''),
       NULLIF(STUFF((SELECT ', ' + QUOTENAME(c2.name)
              FROM sys.index_columns ic2
              JOIN sys.columns c2 ON c2.object_id = ic2.object_id AND c2.column_id = ic2.column_id
              WHERE ic2.object_id = i.object_id AND ic2.index_id = i.index_id
                AND ic2.is_included_column = 1
              ORDER BY ic2.index_column_id
              FOR XML PATH(''), TYPE).value('.', 'NVARCHAR(MAX)'), 1, 2, N''), N''),
       CASE WHEN i.has_filter = 1 THEN i.filter_definition ELSE NULL END,
       ISNULL(i.fill_factor, 0), i.is_padded, i.ignore_dup_key,
       i.allow_row_locks, i.allow_page_locks, i.optimize_for_sequential_key,
       ISNULL(st.no_recompute, 0), ca.data_compression_desc, ds.name, ds.type,
       (SELECT CASE WHEN COUNT(DISTINCT ISNULL(pa2.data_compression_desc, N'NONE')) > 1
                    THEN 1 ELSE 0 END
        FROM sys.partitions pa2
        WHERE pa2.object_id = i.object_id AND pa2.index_id = i.index_id)
FROM sys.indexes i
JOIN sys.objects o   ON o.object_id = i.object_id
JOIN sys.data_spaces ds ON ds.data_space_id = i.data_space_id
OUTER APPLY (SELECT TOP 1 pa.data_compression_desc
             FROM sys.partitions pa
             WHERE pa.object_id = i.object_id AND pa.index_id = i.index_id
             ORDER BY pa.partition_number) ca
OUTER APPLY (SELECT TOP 1 s.no_recompute
             FROM sys.stats s
             WHERE s.object_id = i.object_id AND s.name = i.name) st
WHERE i.object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
  AND i.index_id > 0
  AND i.name IS NOT NULL
  AND i.type NOT IN (3, 4)          -- XML / spatial : voir blocages ci-dessous
  AND EXISTS (
        SELECT 1
        FROM sys.index_columns ic
        JOIN @cols t ON t.object_id = ic.object_id
                    AND t.column_id = ic.column_id
                    AND t.need_alter = 1
        WHERE ic.object_id = i.object_id AND ic.index_id = i.index_id
      );

-- B.2 Blocages : dépendances non restaurables => arrêt AVANT modification
DECLARE @blockers TABLE (kind NVARCHAR(60) NOT NULL, detail NVARCHAR(4000) NOT NULL);

-- Index hypothétiques (impossibles à recréer tels quels)
INSERT INTO @blockers
SELECT 'INDEX_HYPOTHETIQUE',
       QUOTENAME(SCHEMA_NAME(o.schema_id)) + N'.' + QUOTENAME(o.name) + N' / ' + QUOTENAME(i.name)
FROM sys.indexes i
JOIN sys.objects o ON o.object_id = i.object_id
WHERE i.object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
  AND i.is_hypothetical = 1;

-- Index columnstore (CLUSTERED = toutes colonnes ; NONCLUSTERED = ensembles
-- de colonnes difficiles à auditer -> arrêt explicite plutôt que perte)
INSERT INTO @blockers
SELECT 'INDEX_COLUMNSTORE',
       QUOTENAME(SCHEMA_NAME(o.schema_id)) + N'.' + QUOTENAME(o.name) + N' / ' + QUOTENAME(i.name)
FROM sys.indexes i
JOIN sys.objects o ON o.object_id = i.object_id
WHERE i.object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
  AND i.type IN (5, 6);

-- Index XML / spatial référençant une table cible (ne peuvent pas porter
-- sur nos colonnes NVARCHAR, mais on vérifie via leurs index_columns)
INSERT INTO @blockers
SELECT 'INDEX_XML_SPATIAL',
       QUOTENAME(SCHEMA_NAME(o.schema_id)) + N'.' + QUOTENAME(o.name) + N' / ' + QUOTENAME(i.name)
FROM sys.indexes i
JOIN sys.objects o ON o.object_id = i.object_id
WHERE i.object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
  AND i.type IN (3, 4)
  AND EXISTS (
        SELECT 1 FROM sys.index_columns ic
        JOIN @cols t ON t.object_id = ic.object_id AND t.column_id = ic.column_id AND t.need_alter = 1
        WHERE ic.object_id = i.object_id AND ic.index_id = i.index_id
      );

-- Partition schemes / filegroups FILESTREAM : la recreation fidèle
-- (ON partition_scheme(colonne) ou ON filegroup non standard pour les
-- index) n'est pas garantie -> arrêt explicite plutôt que perte.
INSERT INTO @blockers
SELECT 'DATA_SPACE_NON_RESTAURABLE', object_name + N' / ' + index_name + N' (' + ISNULL(data_space_type, N'?') + N')'
FROM @idx WHERE data_space_type IS NULL OR data_space_type <> 'FG';

-- Compression sur contrainte PK/UQ : non spécifiable dans ADD CONSTRAINT -> arrêt.
INSERT INTO @blockers
SELECT 'COMPRESSION_CONTRAINTE', object_name + N' / ' + index_name + N' (' + ISNULL(data_compression, N'?') + N')'
FROM @idx
WHERE (is_primary_key = 1 OR is_unique_constraint = 1)
  AND data_compression IS NOT NULL AND data_compression <> 'NONE';

-- Compression différente d'une partition à l'autre : une seule valeur
-- DATA_COMPRESSION au niveau index ne peut pas la restaurer fidèlement
-- (ALTER INDEX ... REBUILD PARTITION = n serait requis) -> arrêt.
INSERT INTO @blockers
SELECT 'COMPRESSION_MIXTE_PARTITION', object_name + N' / ' + index_name
FROM @idx WHERE mixed_compression = 1;

-- INCLUDE / filtre sur contrainte PK/UQ : impossible par définition -> anomalie.
INSERT INTO @blockers
SELECT 'CONTRAINTE_COMPLEXE', object_name + N' / ' + index_name
FROM @idx
WHERE (is_primary_key = 1 OR is_unique_constraint = 1)
  AND (include_cols IS NOT NULL OR filter_def IS NOT NULL);

-- Vues schema-bound / vues indexées référençant une colonne à modifier :
-- ALTER COLUMN échouerait ("The object '...' is dependent on column")
-- et la suppression de la vue n'est pas acceptable -> arrêt explicite.
INSERT INTO @blockers
SELECT 'VUE_SCHEMA_LIEE',
       QUOTENAME(SCHEMA_NAME(o.schema_id)) + N'.' + QUOTENAME(o.name)
FROM sys.sql_expression_dependencies d
JOIN sys.objects o ON o.object_id = d.referencing_id
JOIN sys.sql_modules m ON m.object_id = d.referencing_id AND m.is_schema_bound = 1
JOIN @cols t ON t.need_alter = 1
            AND d.referenced_id = t.object_id
            AND (d.referenced_minor_id = t.column_id OR d.referenced_minor_id = 0)
WHERE o.type IN ('V', 'IF', 'IT')
GROUP BY SCHEMA_NAME(o.schema_id), o.name;

-- Tables temporelles (system-versioned) ou memory-optimized :
-- ALTER COLUMN a des règles spécifiques -> arrêt explicite.
INSERT INTO @blockers
SELECT 'TABLE_SPECIALISEE', QUOTENAME(SCHEMA_NAME(t.schema_id)) + N'.' + QUOTENAME(t.name)
FROM sys.tables t
WHERE t.object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
  AND (t.temporal_type <> 0 OR t.is_memory_optimized = 1);

-- Colonnes calculées dépendant d'une colonne à modifier : ALTER COLUMN
-- échouerait ; la recreation fiable n'est pas garantie -> arrêt.
INSERT INTO @blockers
SELECT 'COLONNE_CALCULEE',
       QUOTENAME(SCHEMA_NAME(o.schema_id)) + N'.' + QUOTENAME(o.name) + N'.' + QUOTENAME(cc.name)
       + N' = ' + cc.definition
FROM sys.computed_columns cc
JOIN sys.objects o ON o.object_id = cc.object_id
WHERE EXISTS (
    SELECT 1
    FROM sys.sql_expression_dependencies d
    JOIN @cols t ON t.object_id = d.referenced_id
                AND t.column_id = d.referenced_minor_id
                AND t.need_alter = 1
    WHERE d.referencing_id = cc.object_id
      AND d.referencing_minor_id = cc.column_id
);

-- Contrainte PK/UQ que nous devrions supprimer alors qu'une FK y fait
-- référence : DROP CONSTRAINT échouerait (ou casserait la FK) -> arrêt.
INSERT INTO @blockers
SELECT DISTINCT 'CONTRAINTE_REF_PAR_FK', x.object_name + N' / ' + x.index_name
FROM @idx x
WHERE (x.is_primary_key = 1 OR x.is_unique_constraint = 1)
  AND EXISTS (
        SELECT 1
        FROM sys.foreign_key_columns fkc
        WHERE fkc.referenced_object_id = x.object_id
          AND fkc.referenced_column_id IN (
                SELECT ic.column_id
                FROM sys.index_columns ic
                JOIN sys.indexes i2 ON i2.object_id = ic.object_id AND i2.index_id = ic.index_id
                WHERE i2.object_id = x.object_id AND i2.name = x.index_name
                  AND ic.is_included_column = 0
              )
      );

-- Filegroup d'une contrainte PK/UQ différent de celui de la table
-- (contraintes non recréables avec ON filegroup de façon fiable) -> arrêt.
INSERT INTO @blockers
SELECT 'CONTRAINTE_FILEGROUP', x.object_name + N' / ' + x.index_name
FROM @idx x
WHERE (x.is_primary_key = 1 OR x.is_unique_constraint = 1)
  AND x.data_space_name IS NOT NULL
  AND EXISTS (
        SELECT 1
        FROM sys.indexes h
        JOIN sys.data_spaces hd ON hd.data_space_id = h.data_space_id
        WHERE h.object_id = x.object_id AND h.index_id = 0
          AND hd.name <> x.data_space_name
      );

IF EXISTS (SELECT 1 FROM @blockers)
BEGIN
    DECLARE @blkMsg NVARCHAR(4000) =
        N'Migration v7 interrompue AVANT toute modification. '
        + N'Dépendances non capturables/restaurables détectées :' + CHAR(13) + CHAR(10)
        + STUFF((SELECT CHAR(13) + CHAR(10) + N'  - [' + kind + N'] ' + detail
                 FROM @blockers ORDER BY kind, detail
                 FOR XML PATH(''), TYPE).value('.', 'NVARCHAR(MAX)'), 1, 2, N'');
    THROW 50030, @blkMsg, 1;
END

-- B.3 Avertissements non bloquants : FK et objets SQL dépendants
DECLARE @fkWarn NVARCHAR(MAX);
;WITH fkcols AS (
    SELECT DISTINCT fk.name AS fk_name
    FROM sys.foreign_keys fk
    JOIN sys.foreign_key_columns fkc ON fkc.constraint_object_id = fk.object_id
    JOIN @cols t ON t.need_alter = 1 AND (
            (fkc.parent_object_id      = t.object_id AND fkc.parent_column_id      = t.column_id)
         OR (fkc.referenced_object_id = t.object_id AND fkc.referenced_column_id = t.column_id))
)
SELECT @fkWarn = STUFF((SELECT N', ' + fk_name FROM fkcols FOR XML PATH(''), TYPE).value('.', 'NVARCHAR(MAX)'), 1, 2, N'')
FROM fkcols;

IF @fkWarn IS NOT NULL
    PRINT 'AVERTISSEMENT v7 : clés étrangères détectées sur les colonnes modifiées (' + @fkWarn
        + '). Elles ne sont NI supprimées NI recréées par cette migration. '
        + 'L''élargissement NVARCHAR est une opération dans la même transaction que tout le reste : '
        + 'si SQL Server jugeait une FK incompatible avec le nouveau type, l''ALTER COLUMN échouerait '
        + 'et TOUT serait annulé (rollback) — jamais d''état partiel. '
        + 'L''état réel des FK est revérifié après commit à l''étape D.';

DECLARE @depCount INT = (
    SELECT COUNT(*)
    FROM sys.sql_expression_dependencies d
    JOIN @cols t ON t.need_alter = 1
                AND d.referenced_id = t.object_id
                AND d.referenced_minor_id = t.column_id
);
IF @depCount > 0
    PRINT 'INFO v7 : ' + CAST(@depCount AS NVARCHAR(10))
        + ' référence(s) de schéma (vues, procédures, etc.) pointent vers les colonnes modifiées. '
        + 'ALTER COLUMN ne les invalide pas, mais une revue fonctionnelle est recommandée.';

DECLARE @ckCount INT = (
    SELECT COUNT(*)
    FROM sys.check_constraints cc
    WHERE cc.parent_object_id IN (SELECT object_id FROM @cols WHERE need_alter = 1)
);
IF @ckCount > 0
    PRINT 'INFO v7 : ' + CAST(@ckCount AS NVARCHAR(10)) + ' contrainte(s) CHECK présentes sur les tables cibles (conservées telles quelles).';

-- B.4 Capture des contraintes DEFAULT sur les colonnes à modifier
DECLARE @defs TABLE (
    object_id       INT          NOT NULL,
    schema_name     SYSNAME      NOT NULL,
    object_name     SYSNAME      NOT NULL,
    column_name     SYSNAME      NOT NULL,
    constraint_name SYSNAME      NOT NULL,
    definition      NVARCHAR(MAX) NOT NULL
);

INSERT INTO @defs (object_id, schema_name, object_name, column_name, constraint_name, definition)
SELECT dc.parent_object_id, SCHEMA_NAME(o.schema_id), o.name, c.name, dc.name, dc.definition
FROM sys.default_constraints dc
JOIN sys.objects o ON o.object_id = dc.parent_object_id
JOIN sys.columns c ON c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id
JOIN @cols t ON t.object_id = dc.parent_object_id AND t.column_id = c.column_id AND t.need_alter = 1;

-- ============================================================
-- ÉTAPE C — Modification dans UNE SEULE transaction
-- (CRIT-02 + CRIT-03 atomiques : tout échec => rollback global)
-- ============================================================
BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @sql        NVARCHAR(MAX);
    DECLARE @objRef     NVARCHAR(400);
    DECLARE @sch        SYSNAME;
    DECLARE @obj        SYSNAME;
    DECLARE @col        SYSNAME;
    DECLARE @idxName    SYSNAME;
    DECLARE @idxId      INT;
    DECLARE @isPK       BIT;
    DECLARE @isUqCons   BIT;
    DECLARE @isUniq     BIT;
    DECLARE @typeDesc   NVARCHAR(60);
    DECLARE @isDis      BIT;
    DECLARE @keyCols    NVARCHAR(MAX);
    DECLARE @incCols    NVARCHAR(MAX);
    DECLARE @fltDef     NVARCHAR(MAX);
    DECLARE @fillFac    INT;
    DECLARE @padded     BIT;
    DECLARE @ignDup     BIT;
    DECLARE @alRow      BIT;
    DECLARE @alPage     BIT;
    DECLARE @optSeq     BIT;
    DECLARE @noRecomp   BIT;
    DECLARE @comp       NVARCHAR(60);
    DECLARE @fgName     SYSNAME;
    DECLARE @dsType     CHAR(2);
    DECLARE @isNullable BIT;
    DECLARE @coll       SYSNAME;
    DECLARE @tgtLen     INT;
    DECLARE @defExpr    NVARCHAR(MAX);
    DECLARE @clType     NVARCHAR(20);
    DECLARE @withOpts   NVARCHAR(MAX);

    -- C.1 Suppression des contraintes DEFAULT
    DECLARE curDef CURSOR LOCAL FAST_FORWARD FOR
        SELECT schema_name, object_name, constraint_name FROM @defs;
    OPEN curDef;
    FETCH NEXT FROM curDef INTO @sch, @obj, @idxName;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @sql = N'ALTER TABLE ' + QUOTENAME(@sch) + N'.' + QUOTENAME(@obj)
                 + N' DROP CONSTRAINT ' + QUOTENAME(@idxName);
        EXEC sp_executesql @sql;
        FETCH NEXT FROM curDef INTO @sch, @obj, @idxName;
    END
    CLOSE curDef; DEALLOCATE curDef;

    -- C.2 Suppression des index / contraintes PK / UNIQUE capturés
    DECLARE curDropIdx CURSOR LOCAL FAST_FORWARD FOR
        SELECT schema_name, object_name, index_name, is_primary_key, is_unique_constraint
        FROM @idx ORDER BY object_id, index_id;
    OPEN curDropIdx;
    FETCH NEXT FROM curDropIdx INTO @sch, @obj, @idxName, @isPK, @isUqCons;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        IF @isPK = 1 OR @isUqCons = 1
            SET @sql = N'ALTER TABLE ' + QUOTENAME(@sch) + N'.' + QUOTENAME(@obj)
                     + N' DROP CONSTRAINT ' + QUOTENAME(@idxName);
        ELSE
            SET @sql = N'DROP INDEX ' + QUOTENAME(@idxName)
                     + N' ON ' + QUOTENAME(@sch) + N'.' + QUOTENAME(@obj);
        EXEC sp_executesql @sql;
        FETCH NEXT FROM curDropIdx INTO @sch, @obj, @idxName, @isPK, @isUqCons;
    END
    CLOSE curDropIdx; DEALLOCATE curDropIdx;

    -- C.3 ALTER COLUMN (nullabilité et collation préservées)
    DECLARE curCol CURSOR LOCAL FAST_FORWARD FOR
        SELECT schema_name, object_name, column_name, is_nullable, collation_name, target_len
        FROM @cols WHERE need_alter = 1;
    OPEN curCol;
    FETCH NEXT FROM curCol INTO @sch, @obj, @col, @isNullable, @coll, @tgtLen;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @sql = N'ALTER TABLE ' + QUOTENAME(@sch) + N'.' + QUOTENAME(@obj)
                 + N' ALTER COLUMN ' + QUOTENAME(@col)
                 + N' NVARCHAR(' + CAST(@tgtLen AS NVARCHAR(10)) + N')'
                 + ISNULL(N' COLLATE ' + @coll, N'')
                 + CASE WHEN @isNullable = 1 THEN N' NULL' ELSE N' NOT NULL' END;
        EXEC sp_executesql @sql;
        FETCH NEXT FROM curCol INTO @sch, @obj, @col, @isNullable, @coll, @tgtLen;
    END
    CLOSE curCol; DEALLOCATE curCol;

    -- C.4 Recreation des index / contraintes PK / UNIQUE
    DECLARE curRecIdx CURSOR LOCAL FAST_FORWARD FOR
        SELECT schema_name, object_name, index_name, index_id,
               is_primary_key, is_unique, is_unique_constraint, type_desc, is_disabled,
               key_cols, include_cols, filter_def,
               fill_factor, is_padded, ignore_dup_key, allow_row_locks, allow_page_locks,
               optimize_seq_key, no_recompute, data_compression, data_space_name, data_space_type
        FROM @idx ORDER BY object_id, index_id;
    OPEN curRecIdx;
    FETCH NEXT FROM curRecIdx INTO @sch, @obj, @idxName, @idxId,
        @isPK, @isUniq, @isUqCons, @typeDesc, @isDis,
        @keyCols, @incCols, @fltDef,
        @fillFac, @padded, @ignDup, @alRow, @alPage,
        @optSeq, @noRecomp, @comp, @fgName, @dsType;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @objRef = QUOTENAME(@sch) + N'.' + QUOTENAME(@obj);
        SET @clType = CASE WHEN @typeDesc = 'CLUSTERED' THEN N'CLUSTERED' ELSE N'NONCLUSTERED' END;

        -- Options WITH communes (index et contraintes)
        SET @withOpts = N'';
        IF @padded   = 1 SET @withOpts = @withOpts + N'PAD_INDEX = ON, ';
        IF @fillFac  > 0 SET @withOpts = @withOpts + N'FILLFACTOR = ' + CAST(@fillFac AS NVARCHAR(3)) + N', ';
        IF @ignDup   = 1 SET @withOpts = @withOpts + N'IGNORE_DUP_KEY = ON, ';
        IF @alRow    = 0 SET @withOpts = @withOpts + N'ALLOW_ROW_LOCKS = OFF, ';
        IF @alPage   = 0 SET @withOpts = @withOpts + N'ALLOW_PAGE_LOCKS = OFF, ';
        IF @optSeq   = 1 SET @withOpts = @withOpts + N'OPTIMIZE_FOR_SEQUENTIAL_KEY = ON, ';
        IF @noRecomp = 1 SET @withOpts = @withOpts + N'STATISTICS_NORECOMPUTE = ON, ';
        IF @isPK = 0 AND @isUqCons = 0
           AND @comp IS NOT NULL AND @comp <> 'NONE'
            SET @withOpts = @withOpts + N'DATA_COMPRESSION = ' + @comp + N', ';
        IF LEN(@withOpts) > 0
            SET @withOpts = N' WITH (' + LEFT(@withOpts, LEN(@withOpts) - 1) + N')';

        IF @isPK = 1
        BEGIN
            SET @sql = N'ALTER TABLE ' + @objRef
                     + N' ADD CONSTRAINT ' + QUOTENAME(@idxName)
                     + N' PRIMARY KEY ' + @clType + N' (' + @keyCols + N')' + @withOpts;
        END
        ELSE IF @isUqCons = 1
        BEGIN
            SET @sql = N'ALTER TABLE ' + @objRef
                     + N' ADD CONSTRAINT ' + QUOTENAME(@idxName)
                     + N' UNIQUE ' + @clType + N' (' + @keyCols + N')' + @withOpts;
        END
        ELSE
        BEGIN
            SET @sql = N'CREATE ' + CASE WHEN @isUniq = 1 THEN N'UNIQUE ' ELSE N'' END
                     + @clType + N' INDEX ' + QUOTENAME(@idxName)
                     + N' ON ' + @objRef + N' (' + @keyCols + N')'
                     + ISNULL(N' INCLUDE (' + @incCols + N')', N'')
                     + ISNULL(N' WHERE '  + @fltDef,   N'')
                     + @withOpts
                     + CASE WHEN @dsType = 'FG' AND @fgName IS NOT NULL
                            THEN N' ON ' + QUOTENAME(@fgName) ELSE N'' END;
        END
        EXEC sp_executesql @sql;

        -- Restaurer l'état désactivé le cas échéant
        IF @isDis = 1 AND @isPK = 0 AND @isUqCons = 0
        BEGIN
            SET @sql = N'ALTER INDEX ' + QUOTENAME(@idxName) + N' ON ' + @objRef + N' DISABLE';
            EXEC sp_executesql @sql;
        END

        FETCH NEXT FROM curRecIdx INTO @sch, @obj, @idxName, @idxId,
            @isPK, @isUniq, @isUqCons, @typeDesc, @isDis,
            @keyCols, @incCols, @fltDef,
            @fillFac, @padded, @ignDup, @alRow, @alPage,
            @optSeq, @noRecomp, @comp, @fgName, @dsType;
    END
    CLOSE curRecIdx; DEALLOCATE curRecIdx;

    -- C.5 Restauration des contraintes DEFAULT
    DECLARE curRecDef CURSOR LOCAL FAST_FORWARD FOR
        SELECT schema_name, object_name, column_name, constraint_name, definition FROM @defs;
    OPEN curRecDef;
    FETCH NEXT FROM curRecDef INTO @sch, @obj, @col, @idxName, @defExpr;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @sql = N'ALTER TABLE ' + QUOTENAME(@sch) + N'.' + QUOTENAME(@obj)
                 + N' ADD CONSTRAINT ' + QUOTENAME(@idxName)
                 + N' DEFAULT ' + @defExpr + N' FOR ' + QUOTENAME(@col);
        EXEC sp_executesql @sql;
        FETCH NEXT FROM curRecDef INTO @sch, @obj, @col, @idxName, @defExpr;
    END
    CLOSE curRecDef; DEALLOCATE curRecDef;

    COMMIT TRANSACTION;
    PRINT 'CRIT-02/CRIT-03 appliqués : mouvements.origine_geo/destination_geo -> NVARCHAR(10), immobilisations.code_full -> NVARCHAR(17). Index, contraintes et DEFAULT restaurés.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    PRINT 'ERREUR v7 : ' + ERROR_MESSAGE();
    THROW;
END CATCH
GO

-- ============================================================
-- ÉTAPE D — Portail de vérification + état post-migration
-- Le portail garantit qu'aucun échec des étapes A à C ne produit
-- un faux succès ici (redondant avec :ON ERROR EXIT, mais protège
-- aussi les exécutions batch-par-batch hors sqlcmd).
-- ============================================================
IF EXISTS (
    SELECT 1 FROM sys.columns c
    WHERE (c.object_id = OBJECT_ID('dbo.mouvements')
           AND c.name IN ('origine_geo', 'destination_geo')
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 20))
       OR (c.object_id = OBJECT_ID('dbo.immobilisations')
           AND c.name = 'code_full'
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 34))
)
BEGIN
    THROW 50050, N'Migration v7 interrompue : les colonnes cibles ne sont pas conformes après les étapes A à C. Les modifications de schéma ont échoué ou n''ont pas été commitées.', 1;
END

SELECT o.name AS table_name, c.name AS column_name,
       TYPE_NAME(c.system_type_id) AS data_type,
       c.max_length / 2 AS char_length,
       c.is_nullable
FROM sys.columns c
JOIN sys.objects o ON o.object_id = c.object_id
WHERE (o.name = 'mouvements'      AND c.name IN ('origine_geo', 'destination_geo'))
   OR (o.name = 'immobilisations' AND c.name = 'code_full')
ORDER BY o.name, c.name;
GO

-- Vérification post-commit des clés étrangères touchant les colonnes
-- modifiées : preuve objective de leur état (active / trusted) et de
-- la compatibilité des types affichée pour revue manuelle.
SELECT fk.name AS fk_name,
       OBJECT_SCHEMA_NAME(fkc.parent_object_id)      + N'.' + OBJECT_NAME(fkc.parent_object_id)      AS parent_table,
       pc.name AS parent_column,
       TYPE_NAME(pc.system_type_id) AS parent_type,
       CASE WHEN TYPE_NAME(pc.system_type_id) IN ('nvarchar','nchar')
            THEN pc.max_length / 2 ELSE pc.max_length END AS parent_char_len,
       OBJECT_SCHEMA_NAME(fkc.referenced_object_id)   + N'.' + OBJECT_NAME(fkc.referenced_object_id)   AS referenced_table,
       rc.name AS referenced_column,
       TYPE_NAME(rc.system_type_id) AS referenced_type,
       CASE WHEN TYPE_NAME(rc.system_type_id) IN ('nvarchar','nchar')
            THEN rc.max_length / 2 ELSE rc.max_length END AS referenced_char_len,
       fk.is_disabled,
       fk.is_not_trusted
FROM sys.foreign_keys fk
JOIN sys.foreign_key_columns fkc ON fkc.constraint_object_id = fk.object_id
JOIN sys.columns pc ON pc.object_id = fkc.parent_object_id
                  AND pc.column_id = fkc.parent_column_id
JOIN sys.columns rc ON rc.object_id = fkc.referenced_object_id
                  AND rc.column_id = fkc.referenced_column_id
WHERE (fkc.parent_object_id IN (OBJECT_ID('dbo.mouvements'), OBJECT_ID('dbo.immobilisations'))
       AND pc.name IN ('origine_geo', 'destination_geo', 'code_full'))
   OR (fkc.referenced_object_id IN (OBJECT_ID('dbo.mouvements'), OBJECT_ID('dbo.immobilisations'))
       AND rc.name IN ('origine_geo', 'destination_geo', 'code_full'));
GO

-- Rafraîchissement des statistiques des tables modifiées : les
-- statistiques auto sur les colonnes altérées survivent à
-- ALTER COLUMN mais peuvent être obsolètes. UPDATE STATISTICS est
-- non destructif. Gardé par OBJECT_ID pour rester sans effet si les
-- tables sont absentes (cas déjà bloqué en A.1 / portails D-E-F).
IF OBJECT_ID('dbo.mouvements', 'U') IS NOT NULL
    UPDATE STATISTICS dbo.mouvements;
IF OBJECT_ID('dbo.immobilisations', 'U') IS NOT NULL
    UPDATE STATISTICS dbo.immobilisations;
GO

-- ============================================================
-- ÉTAPE E — Procédure sp_create_immobilisation
-- Définition STRICTEMENT IDENTIQUE à migration_v6_fix_sp_create_immobilisation.sql
-- (13 paramètres IN + 3 paramètres OUT, code_full NVARCHAR(17))
-- ============================================================

-- Mêmes garde-fous colonnes que v6 (idempotent, non destructif)
-- + portail : si les colonnes cibles ne sont pas conformes, les
-- étapes A à C ont échoué -> on n'autorise PAS la suite
-- (garde-fous + recréation de la procédure) à s'exécuter.
IF EXISTS (
    SELECT 1 FROM sys.columns c
    WHERE (c.object_id = OBJECT_ID('dbo.mouvements')
           AND c.name IN ('origine_geo', 'destination_geo')
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 20))
       OR (c.object_id = OBJECT_ID('dbo.immobilisations')
           AND c.name = 'code_full'
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 34))
)
BEGIN
    THROW 50051, N'Migration v7 interrompue : colonnes cibles non conformes. La procédure n''a PAS été modifiée. Corrigez l''erreur des étapes A à C puis relancez v7.', 1;
END

IF OBJECT_ID('immobilisations', 'U') IS NOT NULL
   AND COL_LENGTH('immobilisations', 'location_id') IS NULL
BEGIN
    ALTER TABLE immobilisations ADD location_id BIGINT NULL;
    PRINT 'Colonne location_id ajoutée à immobilisations.';
END
GO

-- Contrôle préalable explicite (identique à v6) : etat est requise
-- par l'INSERT de la procédure. AUCUNE création automatique.
IF OBJECT_ID('immobilisations', 'U') IS NULL
   OR COL_LENGTH('immobilisations', 'etat') IS NULL
BEGIN
    DECLARE @etatMsg NVARCHAR(4000) =
        N'Migration v7 interrompue : la table immobilisations ou la colonne etat est absente. '
        + N'Verifiez que migration_v1_base_schema.sql et migration_v2.sql ont été exécutées au préalable. '
        + N'Aucune donnée n''a été modifiée.';
    THROW 50041, @etatMsg, 1;
END
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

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

-- ============================================================
-- ÉTAPE F — Bilan final vérifié : aucun faux succès possible,
-- même si le script est exécuté batch par batch sans :ON ERROR EXIT.
-- ============================================================
IF EXISTS (
    SELECT 1 FROM sys.columns c
    WHERE (c.object_id = OBJECT_ID('dbo.mouvements')
           AND c.name IN ('origine_geo', 'destination_geo')
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 20))
       OR (c.object_id = OBJECT_ID('dbo.immobilisations')
           AND c.name = 'code_full'
           AND (TYPE_NAME(c.system_type_id) <> 'nvarchar' OR c.max_length < 34))
)
BEGIN
    THROW 50052, N'Migration v7 : vérification finale échouée — les colonnes cibles ne sont pas conformes. La migration n''est PAS complète.', 1;
END

IF OBJECT_ID('dbo.sp_create_immobilisation', 'P') IS NULL
   OR NOT EXISTS (
        SELECT 1
        FROM sys.parameters prm
        WHERE prm.object_id = OBJECT_ID('dbo.sp_create_immobilisation')
          AND prm.name = '@out_code_full'
          AND TYPE_NAME(prm.system_type_id) = 'nvarchar'
          AND prm.max_length = 34          -- NVARCHAR(17) = 34 octets
   )
BEGIN
    THROW 50053, N'Migration v7 : la procédure sp_create_immobilisation est absente ou son paramètre @out_code_full n''est pas NVARCHAR(17). La migration n''est PAS complète.', 1;
END

PRINT 'Migration v7 (longueurs de codification + procédure alignée v6) appliquée avec succès — vérifications finales OK.';
GO
