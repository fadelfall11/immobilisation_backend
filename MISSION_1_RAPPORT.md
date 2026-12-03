# MISSION 1 — Compte rendu : Correction de la procédure SQL `sp_create_immobilisation`

**Projet** : `immobilisation_backend`  
**Date** : 2026-12-01  
**Statut** : Corrections appliquées, compilées et testées (en attente de validation avant toute autre mission).

---

## 1. Problème initial

Lors de la création d'une immobilisation (`POST /api/v1/immobilisations` → `ImmobilisationServiceImpl.createImmobilisation()`), la couche Java enregistrait **13 paramètres `IN`** et **3 paramètres `OUT`** pour appeler la procédure stockée SQL Server `sp_create_immobilisation`, alors que le script `src/main/resources/db/migration_v4_stored_procedures.sql` ne déclarait que **11 paramètres `IN`** et **3 paramètres `OUT`**.

Par ailleurs :
- Les champs `description` et `location_id` transmis par Java n'existaient pas dans la signature SQL de `sp_create_immobilisation` (`description` était forcé à `NULL` et `location_id` n'était pas inséré).
- Le DTO `ImmobilisationCreateRequest` autorisait `barcodePrefix` jusqu'à `50` caractères alors que la procédure SQL déclarait `@barcode_prefix NVARCHAR(20)` et que la colonne `barcode_value` fait `50` caractères au total.
- Le bloc `catch (Exception e)` de `ImmobilisationServiceImpl.createImmobilisation()` transformait toute erreur SQL/JDBC en `DuplicateCodeException` (HTTP 409) en exposant `e.getMessage()` brut au client HTTP.

---

## 2. Cause exacte

1. **Évolution non répercutée sur la procédure stockée** : lors de l'ajout des fonctionnalités de description détaillée et de rattachement hiérarchique aux locaux (`migration_v5_locations.sql`), `ImmobilisationServiceImpl.java` a été mis à jour pour transmettre `description` et `location_id` à `sp_create_immobilisation`, mais `migration_v4_stored_procedures.sql` n'a pas été actualisé en conséquence.
2. **Gestion d'exception trop large** : `ImmobilisationServiceImpl` capturait `Exception` de manière indifférenciée et concaténait `e.getMessage()` dans `DuplicateCodeException`, masquant les erreurs techniques SQL (comme un écart de paramètres) sous un faux conflit d'unicité et exposant des messages SQL internes.
3. **Absence de synchronisation sur `barcode_prefix`** : le DTO conservait `@Size(max = 50)` tandis que la procédure stockée utilisait `NVARCHAR(20)` (et `barcode_value` est limité à 50 caractères).
4. **Bugs annexes dans `sp_create_immobilisation`** : absence de `RETURN` après `RAISERROR('Limite de 999 ...')`, calcul `MAX(sequence_code)` excluant `deleted_at IS NOT NULL` (risque de collision sur l'index `UNIQUE` `code_full`), absence de verrou `WITH (UPDLOCK, HOLDLOCK)` et absence de vérification de `barcode_value` avant insertion.

---

## 3. Fichiers modifiés et créés

| Fichier | Action | Rôle |
| :--- | :---: | :--- |
| `src/main/resources/db/migration_v4_stored_procedures.sql` | Modifié | Alignement complet de `sp_create_immobilisation` (13 IN + 3 OUT), prise en charge de `@description`, `@location_id`, `@barcode_prefix`, verrou de séquence et `RETURN` après erreur. |
| `src/main/resources/db/migration_v6_fix_sp_create_immobilisation.sql` | Créé | Migration SQL corrective non destructive pour les bases déjà provisionnées (ajout conditionnel de `location_id` si absent + recréation de `sp_create_immobilisation` sans toucher aux données existantes). |
| `src/main/java/com/antlantconsult/immobilisation_backend/dto/ImmobilisationCreateRequest.java` | Modifié | Alignement de `@Size(max = 20)` sur `barcodePrefix` avec `@barcode_prefix NVARCHAR(20)` et la capacité totale de `barcode_value` (`50`). |
| `src/main/java/com/antlantconsult/immobilisation_backend/service/impl/ImmobilisationServiceImpl.java` | Modifié | Validation préalable de `fournisseurId` et `barcodePrefix`, récupération sécurisée des 3 paramètres `OUT` (`out_id`, `out_code_full`, `out_barcode`), et remplacement du `catch` générique par `mapCreateStoredProcedureException()` sans fuite de message SQL. |
| `src/test/java/com/antlantconsult/immobilisation_backend/service/impl/ImmobilisationServiceImplCreateTest.java` | Créé | 8 tests unitaires vérifiant l'ordre/type/valeur des 16 paramètres, la validation `ROOM` / fournisseur / `barcodePrefix`, et le mapping sécurisé des erreurs SQL. |

---

## 4. Corrections réalisées

### 4.1 Alignement exact des paramètres (`ImmobilisationServiceImpl.java` ↔ `sp_create_immobilisation`)

| # | Nom | Mode | Type Java | Type SQL | Rôle |
| :---: | :--- | :---: | :--- | :--- | :--- |
| 1 | `geo_code` | IN | `String` | `NVARCHAR(10)` | Code géographique normalisé |
| 2 | `analytic_code` | IN | `String` | `CHAR(2)` | Code analytique normalisé |
| 3 | `nature_code` | IN | `String` | `NVARCHAR(2)` | Code nature normalisé |
| 4 | `libelle` | IN | `String` | `NVARCHAR(255)` | Libellé de l'immobilisation |
| 5 | `date_acquisition` | IN | `java.sql.Date` | `DATE` | Date d'acquisition |
| 6 | `valeur` | IN | `BigDecimal` | `DECIMAL(18,2)` | Valeur d'acquisition |
| 7 | `taux_amort` | IN | `BigDecimal` | `DECIMAL(5,2)` | Taux d'amortissement |
| 8 | `methode_amort` | IN | `String` | `NVARCHAR(20)` | Méthode (`LINEAIRE` par défaut) |
| 9 | `fournisseur_id` | IN | `Integer` | `INT` | Identifiant fournisseur (optionnel) |
| 10 | `description` | IN | `String` | `NVARCHAR(MAX)` | Description de l'actif (enregistrée dans `immobilisations.description`) |
| 11 | `location_id` | IN | `Long` | `BIGINT` | Localisation `ROOM` (validée et enregistrée dans `immobilisations.location_id`) |
| 12 | `created_by` | IN | `Integer` | `INT` | Identifiant de l'utilisateur créateur |
| 13 | `barcode_prefix` | IN | `String` | `NVARCHAR(20)` | Préfixe du code-barres (`BC` si vide, max 20 caractères) |
| 14 | `out_id` | OUT | `Long` | `BIGINT OUTPUT` | Identifiant généré (`SCOPE_IDENTITY()`) |
| 15 | `out_code_full` | OUT | `String` | `NVARCHAR(15) OUTPUT` | Code complet généré (`[GEO][ANALYTIC][NATURE][SEQ]`) |
| 16 | `out_barcode` | OUT | `String` | `NVARCHAR(50) OUTPUT` | Code-barres généré (`[PREFIX]-[CODE_FULL]`) |

### 4.2 Règles métier et migration corrective non destructive

- **Localisation (`location_id`)** : vérifiée côté Java (`resolveCreationLocation`) et côté SQL (`asset_locations` actif et `location_type = 'ROOM'`) avant insertion.
- **Codification & séquence** : calcul `ISNULL(MAX(TRY_CAST(sequence_code AS INT)), 0) + 1` avec `WITH (UPDLOCK, HOLDLOCK)` pour éviter les doublons concurrents et les collisions avec des lignes supprimées logiquement (`deleted_at IS NOT NULL`) ; `RETURN` explicite si `@sequence_num > 999`.
- **Code-barres (`barcode_prefix`)** : trim côté Java et SQL, validation `@Size(max = 20)` dans `ImmobilisationCreateRequest`, troncature de sécurité `LEFT(..., 50)` et vérification d'unicité de `barcode_value` en SQL.
- **Migration sans perte de données** : `migration_v6_fix_sp_create_immobilisation.sql` vérifie `COL_LENGTH('immobilisations', 'location_id')` puis remplace uniquement la procédure stockée (`DROP PROCEDURE` + `CREATE PROCEDURE`), sans `DELETE`, `TRUNCATE` ni `DROP TABLE`.

### 4.3 Gestion des exceptions dans `ImmobilisationServiceImpl`

- Les exceptions métier/référentiel (`DuplicateCodeException`, `BusinessException`, `ResourceNotFoundException`) sont propagées telles quelles.
- `mapCreateStoredProcedureException(Throwable)` inspecte la chaîne des causes :
  - Codes SQL `2627` / `2601` ou message d'unicité → `DuplicateCodeException` avec message générique sécurisé (`"Une immobilisation avec ce code ou ce code-barres existe déjà."`).
  - Code SQL `547` ou erreur localisation/`ROOM` → `BusinessException` avec message fonctionnel sécurisé.
  - `"Limite de 999"` → `BusinessException` dédiée.
  - Toute autre erreur SQL/JDBC → journalisée côté serveur (`log.error`) et convertie en `IllegalStateException("Erreur technique lors de la création de l'immobilisation.")` (interceptée par `GlobalExceptionHandler` → HTTP `500` avec `"Erreur serveur interne"`, **sans exposition des messages SQL internes** et **sans faux HTTP 409**).

---

## 5. Résultats de compilation et des tests

1. **Compilation (`mvn clean compile`)** :
   - Résultat : **`BUILD SUCCESS`** (131 fichiers sources compilés en Java 17).
2. **Tests unitaires ciblés (`mvn test -Dtest=ImmobilisationServiceImplCreateTest`)** :
   - Résultat : **`Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`** (`BUILD SUCCESS`).
   - Note technique : l'environnement d'exécution disposant d'une JVM Java 25 (`25.0.2`), Mockito inline (ByteBuddy) ne peut pas instrumenter `jakarta.persistence.EntityManager` ; les tests utilisent des proxies JDK standard (`java.lang.reflect.Proxy`) compatibles Java 17 et Java 25.
3. **Suite de tests complète (`mvn test`)** :
   - Résultat : **`Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`** (`BUILD SUCCESS`), incluant `ImmobilisationBackendApplicationTests.contextLoads()` (1 test) et `ImmobilisationServiceImplCreateTest` (8 tests).

---

## 6. Éléments restants à résoudre (hors périmètre de la Mission 1)

1. **Application de la migration SQL en base cible** : exécuter `src/main/resources/db/migration_v6_fix_sp_create_immobilisation.sql` (ou `migration_v4_stored_procedures.sql`) sur l'instance SQL Server cible si celle-ci utilise encore l'ancienne version à 11 paramètres de `sp_create_immobilisation`.
2. **Capacité de `code_full` (`NVARCHAR(15)`)** : si un `geo_code` dépasse 8 caractères (jusqu'à `NVARCHAR(10)`), la concaténation `[GEO(10)][ANALYTIC(2)][NATURE(2)][SEQ(3)]` atteint 17 caractères pour un champ `code_full` encore défini en `NVARCHAR(15)` (structure de table non modifiée dans cette mission par respect des contraintes).
3. **Autres anomalies de l'audit initial** (conservées intactes conformément aux consignes) : `Mouvement.origineGeo`/`destinationGeo` en `CHAR(3)`, `methodeAmortissement` DTO `max = 50` vs `NVARCHAR(20)`, scripts Docker incomplets, `ddl-auto=update` en `dev`, `DbSessionContextHelper` avec HikariCP, validations manquantes sur d'autres DTOs, etc.
