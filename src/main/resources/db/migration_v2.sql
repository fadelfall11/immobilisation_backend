-- ============================================================
-- Migration ImmobManager v2.0 — Nouvelles tables
-- À exécuter UNE SEULE FOIS sur la base SQL Server
-- ============================================================

-- 1. Plans d'amortissement (calculés automatiquement)
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'plans_amortissement')
BEGIN
    CREATE TABLE plans_amortissement (
        id              BIGINT         IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT       NOT NULL REFERENCES immobilisations(id),
        annee           INT            NOT NULL,
        dotation        DECIMAL(18,2),
        amort_cumule    DECIMAL(18,2),
        vnc             DECIMAL(18,2),
        methode         NVARCHAR(30),
        created_at      DATETIME2      DEFAULT SYSUTCDATETIME(),
        CONSTRAINT uq_plan_immo_annee UNIQUE (immobilisation_id, annee)
    );
    PRINT 'Table plans_amortissement créée.';
END
ELSE PRINT 'Table plans_amortissement déjà existante.';

-- 2. Cessions / Sorties d'actifs
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'cessions')
BEGIN
    CREATE TABLE cessions (
        id                BIGINT         IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id BIGINT         NOT NULL REFERENCES immobilisations(id),
        date_cession      DATE           NOT NULL,
        type_sortie       NVARCHAR(30)   NOT NULL,  -- VENTE, REBUT, DEMANTELEMENT, DON
        prix_cession      DECIMAL(18,2)  DEFAULT 0,
        vnc_cession       DECIMAL(18,2)  DEFAULT 0,
        gain_perte        DECIMAL(18,2)  DEFAULT 0,
        motif             NVARCHAR(500),
        document_ref      NVARCHAR(100),
        created_by        INT,
        created_at        DATETIME2      DEFAULT SYSUTCDATETIME()
    );
    PRINT 'Table cessions créée.';
END
ELSE PRINT 'Table cessions déjà existante.';

-- 3. Réévaluations d'actifs
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'reevaluations')
BEGIN
    CREATE TABLE reevaluations (
        id                  BIGINT        IDENTITY(1,1) PRIMARY KEY,
        immobilisation_id   BIGINT        NOT NULL REFERENCES immobilisations(id),
        date_reevaluation   DATE          NOT NULL,
        norme_appliquee     NVARCHAR(10),   -- IFRS, PCG
        ancienne_valeur     DECIMAL(18,2),
        nouvelle_valeur     DECIMAL(18,2),
        ecart_reevaluation  DECIMAL(18,2),
        commentaire         NVARCHAR(1000),
        created_by          INT,
        created_at          DATETIME2     DEFAULT SYSUTCDATETIME()
    );
    PRINT 'Table reevaluations créée.';
END
ELSE PRINT 'Table reevaluations déjà existante.';

-- 4. Sessions d'inventaire physique
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'sessions_inventaire')
BEGIN
    CREATE TABLE sessions_inventaire (
        id               BIGINT        IDENTITY(1,1) PRIMARY KEY,
        libelle          NVARCHAR(200) NOT NULL,
        date_debut       DATE          NOT NULL,
        date_fin         DATE,
        responsable_id   INT,
        statut           NVARCHAR(20)  DEFAULT 'EN_COURS',  -- EN_COURS, CLOTURE
        taux_inventaire  FLOAT         DEFAULT 0,
        total_actifs     INT           DEFAULT 0,
        actifs_scannes   INT           DEFAULT 0,
        created_by       INT,
        created_at       DATETIME2     DEFAULT SYSUTCDATETIME()
    );
    PRINT 'Table sessions_inventaire créée.';
END
ELSE PRINT 'Table sessions_inventaire déjà existante.';

-- 5. Lignes d'inventaire (un enregistrement par actif par session)
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'inventaire_lignes')
BEGIN
    CREATE TABLE inventaire_lignes (
        id                BIGINT        IDENTITY(1,1) PRIMARY KEY,
        session_id        BIGINT        NOT NULL REFERENCES sessions_inventaire(id),
        immobilisation_id BIGINT        NOT NULL REFERENCES immobilisations(id),
        present           BIT           DEFAULT 0,
        qr_code_scanne    NVARCHAR(100),
        ecart_constate    BIT           DEFAULT 0,
        remarques         NVARCHAR(500),
        date_scan         DATETIME2,
        scanne_par        INT,
        CONSTRAINT uq_inventaire_ligne UNIQUE (session_id, immobilisation_id)
    );
    PRINT 'Table inventaire_lignes créée.';
END
ELSE PRINT 'Table inventaire_lignes déjà existante.';

-- 6. Colonne etat sur immobilisations (si pas déjà présente)
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('immobilisations') AND name = 'etat'
)
BEGIN
    ALTER TABLE immobilisations ADD etat NVARCHAR(50) DEFAULT 'EN_SERVICE';
    PRINT 'Colonne etat ajoutée à immobilisations.';
END
ELSE PRINT 'Colonne etat déjà présente.';

PRINT '============================================================';
PRINT 'Migration ImmobManager v2.0 terminée avec succès.';
PRINT '============================================================';
