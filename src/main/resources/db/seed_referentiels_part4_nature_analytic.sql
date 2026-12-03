-- ============================================================
-- SEED Référentiels – PARTIE 4 : Natures Comptables + Codes Analytiques
-- ============================================================
USE immobilisations_db;
GO

-- ══════════════════════════════════════════════════════════════
-- NATURES COMPTABLES (30 codes)
-- ══════════════════════════════════════════════════════════════
MERGE INTO nature_ref AS tgt
USING (VALUES
('A',  N'Agencement et Aménagements',                    SYSUTCDATETIME()),
('B',  N'Aménagement de bureau',                         SYSUTCDATETIME()),
('C',  N'Aménagements Verts',                            SYSUTCDATETIME()),
('D',  N'Autres Aménagements',                           SYSUTCDATETIME()),
('E',  N'Bâtiments',                                     SYSUTCDATETIME()),
('F',  N'Groupe électrogène',                            SYSUTCDATETIME()),
('G',  N'Logiciels',                                     SYSUTCDATETIME()),
('H',  N'Installations Techniques et climatisations',    SYSUTCDATETIME()),
('J',  N'Terrain',                                       SYSUTCDATETIME()),
('K',  N'Matériel de bureau',                            SYSUTCDATETIME()),
('L',  N'Matériel de Communication',                     SYSUTCDATETIME()),
('M',  N'Matériel électrique',                           SYSUTCDATETIME()),
('N',  N'Matériel engin',                                SYSUTCDATETIME()),
('O',  N'Matériel d''exploitation',                      SYSUTCDATETIME()),
('P',  N'Matériel Informatique',                         SYSUTCDATETIME()),
('Q',  N'Matériel Labo',                                 SYSUTCDATETIME()),
('R',  N'Matériel et outillage',                         SYSUTCDATETIME()),
('S',  N'Matériel de Transport',                         SYSUTCDATETIME()),
('T',  N'Matériel de Bureau',                            SYSUTCDATETIME()),
('U',  N'Matériel Industriel',                           SYSUTCDATETIME()),
('V',  N'Réseaux',                                       SYSUTCDATETIME()),
('W',  N'Matériel et Mobilier de logement',              SYSUTCDATETIME()),
('X',  N'Bâtiment logement et outillage industriel',     SYSUTCDATETIME()),
('Y',  N'Autre aménagement de bureau',                   SYSUTCDATETIME()),
('Z',  N'Aménagement de passerelle',                     SYSUTCDATETIME()),
('1A', N'Matériel d''emballage',                         SYSUTCDATETIME()),
('1B', N'Installation ascenseur',                        SYSUTCDATETIME()),
('1C', N'Mur d''enceinte de la Cimenterie',              SYSUTCDATETIME()),
('1D', N'Réseau eau potable incendie',                   SYSUTCDATETIME()),
('1E', N'Voieries et assainissements',                   SYSUTCDATETIME())
) AS src (nature_code, libelle, created_at)
ON tgt.nature_code = src.nature_code
WHEN NOT MATCHED THEN
    INSERT (nature_code, libelle, created_at) VALUES (src.nature_code, src.libelle, src.created_at);
GO

PRINT 'Natures comptables insérées : ' + CAST(@@ROWCOUNT AS NVARCHAR) + ' lignes.';
GO

-- ══════════════════════════════════════════════════════════════
-- CODES ANALYTIQUES (13 codes principaux)
-- ══════════════════════════════════════════════════════════════
MERGE INTO analytic_ref AS tgt
USING (VALUES
-- ─── 1X : USINE ───────────────────────────────────────────────
('11', N'Préparation matière',                            SYSUTCDATETIME()),
('12', N'Broyage cru',                                   SYSUTCDATETIME()),
('13', N'Cuisson',                                       SYSUTCDATETIME()),
('14', N'Broyage ciment',                                SYSUTCDATETIME()),
('15', N'Ensachage et expédition',                       SYSUTCDATETIME()),
('16', N'Annexes usine',                                 SYSUTCDATETIME()),
('17', N'Broyage Charbon',                               SYSUTCDATETIME()),

-- ─── 2X : ADMINISTRATION ──────────────────────────────────────
('21', N'Direction Générale',                            SYSUTCDATETIME()),
('22', N'Exploitation',                                  SYSUTCDATETIME()),
('23', N'Approvisionnements',                            SYSUTCDATETIME()),
('24', N'Ressources Humaines',                           SYSUTCDATETIME()),
('25', N'Secrétariat Général',                           SYSUTCDATETIME()),
('26', N'Annexes administrations',                       SYSUTCDATETIME())
) AS src (analytic_code, libelle, created_at)
ON tgt.analytic_code = src.analytic_code
WHEN NOT MATCHED THEN
    INSERT (analytic_code, libelle, created_at) VALUES (src.analytic_code, src.libelle, src.created_at);
GO

-- ─── Sous-codes analytiques détaillés (stockés avec 2 chiffres via parent) ───
-- NOTE: Les sous-codes (111, 112...) sont gérés dans la description/libellé
-- car la colonne analytic_code est CHAR(2). Les niveaux fins sont informatifs.

PRINT 'Codes analytiques insérés : ' + CAST(@@ROWCOUNT AS NVARCHAR) + ' lignes.';
GO

-- ══════════════════════════════════════════════════════════════
-- TABLE DE RÉFÉRENCE : Sous-codes analytiques (table séparée)
-- Créer si elle n'existe pas pour la hiérarchie analytique
-- ══════════════════════════════════════════════════════════════
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'analytic_ref_detail')
BEGIN
    CREATE TABLE analytic_ref_detail (
        id              INT            IDENTITY(1,1) PRIMARY KEY,
        analytic_code   CHAR(2)        NOT NULL REFERENCES analytic_ref(analytic_code),
        sub_code        NVARCHAR(10)   NOT NULL,
        libelle         NVARCHAR(300)  NOT NULL,
        created_at      DATETIME2      DEFAULT SYSUTCDATETIME()
    );
    PRINT 'Table analytic_ref_detail créée.';
END
GO

MERGE INTO analytic_ref_detail AS tgt
USING (VALUES
-- Sous-codes Usine / Préparation matière
('11', '111', N'Concassage primaire (131)'),
('11', '112', N'Analyseur Gamma (132)'),
('11', '113', N'Alimentation et stockage ajouts (133)'),
('11', '114', N'Préhomo circulaire (151)'),
-- Broyage cru
('12', '121', N'Reprise des ajouts (153)'),
('12', '122', N'Alimentation trémie broyeuse crue (161)'),
('12', '123', N'Alimentation broyeur cru (331)'),
('12', '124', N'Broyeur farine cru (341)'),
-- Cuisson
('13', '131', N'Transport farine cru (342)'),
('13', '132', N'Dépoussiérage four et cru (351)'),
('13', '133', N'Extraction CF silo + LOW (361)'),
('13', '134', N'Pré chauffeur et Pré calcinateur (421)'),
('13', '135', N'Four Rotatif Klin (431)'),
('13', '136', N'Refroidisseur Clinker (441)'),
('13', '137', N'Dépoussiérage Refroidisseur (442)'),
('13', '138', N'Transport Clinker (471)'),
-- Broyage ciment
('14', '140', N'Compresseur (741)'),
('14', '141', N'Divers Partie (751)'),
('14', '142', N'Réservoir d''eau process (762)'),
('14', '143', N'Trémies Ciment (481)'),
('14', '144', N'Alimentation Broyage Ciment (521)'),
('14', '145', N'Broyage Ciment (541)'),
('14', '146', N'Dépoussiérage Broyage Ciment (542)'),
('14', '147', N'Transport Ciment Broyeur (551)'),
('14', '148', N'Silo de Stockage Ciment (621)'),
('14', '149', N'Autres annexes broyage ciment (742, 752, 731)'),
-- Ensachage et expédition
('15', '151', N'Ligne d''ensachage 1 (641)'),
('15', '152', N'Ligne d''ensachage 2 (642)'),
('15', '153', N'Chargement en vrac des camions (651)'),
('15', '154', N'Chargement Camion Ligne N 1 (661)'),
('15', '155', N'Pont Bascule (951)'),
('15', '156', N'Chargement Camion Ligne N 2 (662)'),
-- Annexes usine
('16', '161', N'Bâtiment de commande'),
('16', '162', N'Atelier et bâtiment des services et annexes'),
('16', '163', N'Réseaux divers'),
('16', '164', N'Electricité et rattaché clinker'),
('16', '165', N'Electricité et rattaché ciment'),
('16', '166', N'Autres annexes usine'),
-- Broyage Charbon
('17', '171', N'Bâtiment Hagards stockage charbon'),
('17', '172', N'Bâtiment Atelier broyage charbon'),
('17', '173', N'Bâtiment stockages explosifs'),
('17', '174', N'Aménagement Piste mise en définitif'),
('17', '175', N'Installation technique Broyeur charbon'),
-- Direction Générale
('21', '211', N'Direction exécutive (PDG, DGA et conseillers)'),
('21', '212', N'Management qualité'),
('21', '213', N'Informatique'),
('21', '214', N'Géologie'),
-- Exploitation
('22', '221', N'Production'),
('22', '222', N'Process'),
('22', '223', N'Contrôle qualité'),
('22', '224', N'Entretien'),
('22', '225', N'HSE (Hygiène Sécurité Entretien)'),
('22', '226', N'Génie civil'),
('22', '227', N'Electricité'),
('22', '228', N'Administration exploitation'),
-- Approvisionnements
('23', '231', N'Achat'),
('23', '232', N'Approvisionnement Technique'),
-- Ressources Humaines
('24', '241', N'Personnel'),
-- Secrétariat Général
('25', '251', N'Finance'),
('25', '252', N'Comptabilité'),
('25', '253', N'Commercial'),
-- Annexes administrations
('26', '261', N'Bâtiments administratifs'),
('26', '262', N'Administratifs Rufisque'),
('26', '263', N'Sous-traitants'),
('26', '264', N'Autres annexes administration'),
('26', '265', N'Projet extension'),
('26', '266', N'Ligne 3'),
('26', '267', N'Bureaux Préfabriqués Nouvelle Carrière de Bandia'),
('26', '268', N'Bureaux Préfabriqués Carrière de Tchiky')
) AS src (analytic_code, sub_code, libelle)
ON tgt.analytic_code = src.analytic_code AND tgt.sub_code = src.sub_code
WHEN NOT MATCHED THEN
    INSERT (analytic_code, sub_code, libelle) VALUES (src.analytic_code, src.sub_code, src.libelle);
GO

PRINT 'Sous-codes analytiques insérés : ' + CAST(@@ROWCOUNT AS NVARCHAR) + ' lignes.';
GO

PRINT '=== SEED RÉFÉRENTIELS TERMINÉ ===';
PRINT 'Natures comptables : OK';
PRINT 'Codes analytiques  : OK';
PRINT 'Sous-codes détail  : OK';
GO
