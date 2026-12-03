#!/usr/bin/env bash
set -euo pipefail

SQLCMD=/opt/mssql-tools/bin/sqlcmd
DB_NAME=immobilisations_db
DB_PASSWORD="${DB_PASSWORD:?DB_PASSWORD must be set}"
APP_DB_PASSWORD="${APP_DB_PASSWORD:?APP_DB_PASSWORD must be set}"
APP_ENV="${APP_ENV:-prod}"

if [[ "$APP_DB_PASSWORD" == "$DB_PASSWORD" ]]; then
  echo "APP_DB_PASSWORD must be different from the SQL Server administrator password." >&2
  exit 1
fi

if [[ ${#APP_DB_PASSWORD} -lt 32 || ! "$APP_DB_PASSWORD" =~ ^[A-Za-z0-9+/_=-]+$ \
   || ! "$APP_DB_PASSWORD" =~ [A-Z] || ! "$APP_DB_PASSWORD" =~ [a-z] \
   || ! "$APP_DB_PASSWORD" =~ [0-9] || ! "$APP_DB_PASSWORD" =~ [+/=_-] ]]; then
  echo "APP_DB_PASSWORD must be at least 32 characters and contain upper, lower, numeric and safe symbol characters." >&2
  exit 1
fi

if [[ "$APP_ENV" != "prod" && "$APP_ENV" != "dev" ]]; then
  echo "APP_ENV must be prod or dev for database initialization." >&2
  exit 1
fi

run_sql() {
  "$SQLCMD" -S sqlserver -U sa -P "$DB_PASSWORD" -b "$@"
}

database_exists="$(run_sql -h -1 -W -Q "SET NOCOUNT ON; SELECT CASE WHEN DB_ID(N'${DB_NAME}') IS NULL THEN 0 ELSE 1 END;" | tr -d '[:space:]')"
if [[ "$database_exists" != "1" ]]; then
  run_sql -i /db-scripts/migration_v1_base_schema.sql
fi

run_sql -d "$DB_NAME" -Q "
IF OBJECT_ID(N'dbo.schema_migrations', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.schema_migrations (
        version VARCHAR(100) NOT NULL PRIMARY KEY,
        applied_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    );
END
"

apply_migration() {
  local version="$1"
  local script="$2"
  local applied
  applied="$(run_sql -d "$DB_NAME" -h -1 -W -Q "SET NOCOUNT ON; SELECT COUNT(*) FROM dbo.schema_migrations WHERE version = '${version}';" | tr -d '[:space:]')"

  if [[ "$applied" == "1" ]]; then
    echo "Migration $version dÃ©jÃ  appliquÃ©e."
    return
  fi

  echo "Application de la migration $version ($script)..."
  run_sql -d "$DB_NAME" -i "/db-scripts/$script"
  run_sql -d "$DB_NAME" -Q "INSERT INTO dbo.schema_migrations (version) VALUES ('${version}');"
}

apply_migration "000-v1-base-schema" "migration_v1_base_schema.sql"
apply_migration "001-users" "migration_utilisateurs.sql"
apply_migration "002-v2" "migration_v2.sql"
apply_migration "003-v3" "migration_v3_geo_widen.sql"
apply_migration "004-v5-locations" "migration_v5_locations.sql"
apply_migration "005-v4-procedures" "migration_v4_stored_procedures.sql"
apply_migration "006-v6-procedure-fix" "migration_v6_fix_sp_create_immobilisation.sql"
apply_migration "007-v7-codification" "migration_v7_fix_codification_lengths.sql"
apply_migration "008-seed-geo-a-d" "seed_referentiels_part1_geo.sql"
apply_migration "009-seed-geo-e-n" "seed_referentiels_part2_geo.sql"
apply_migration "010-seed-geo-r-z" "seed_referentiels_part3_geo.sql"
apply_migration "011-seed-nature-analytic" "seed_referentiels_part4_nature_analytic.sql"
apply_migration "012-v8-backend-hardening" "migration_v8_backend_hardening.sql"

echo "Provisioning least-privilege application login..."
run_sql -v APP_DB_PASSWORD="$APP_DB_PASSWORD" -d "$DB_NAME" -Q "
IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = N'immobilisation_app')
BEGIN
    CREATE LOGIN [immobilisation_app]
        WITH PASSWORD = N'\$(APP_DB_PASSWORD)', CHECK_POLICY = ON, DEFAULT_DATABASE = [immobilisations_db];
END
ELSE
BEGIN
    ALTER LOGIN [immobilisation_app]
        WITH PASSWORD = N'\$(APP_DB_PASSWORD)', CHECK_POLICY = ON, DEFAULT_DATABASE = [immobilisations_db];
END;

IF DATABASE_PRINCIPAL_ID(N'immobilisation_app') IS NULL
    CREATE USER [immobilisation_app] FOR LOGIN [immobilisation_app];
ELSE
    ALTER USER [immobilisation_app] WITH LOGIN = [immobilisation_app];

GRANT SELECT, INSERT, UPDATE, DELETE ON SCHEMA::dbo TO [immobilisation_app];
GRANT EXECUTE ON SCHEMA::dbo TO [immobilisation_app];
"

echo "Initialisation et migrations terminÃ©es."
