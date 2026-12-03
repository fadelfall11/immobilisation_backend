# Configuration Docker

## 🚀 Démarrer avec Docker

### Prérequis
- Docker Desktop installé et en cours d'exécution

### Lancer la base de données SQL Server

```bash
docker-compose up -d sqlserver
```

Cela va :
- Télécharger l'image SQL Server 2022
- Créer un conteneur nommé `immobilisations-db`
- Exposer le port 1433 sur `localhost:1433`
- Attendre que la BD soit prête (~30s)

### Vérifier que la BD est en ligne

```bash
docker-compose ps
```

Le status doit être `healthy` (vert) ✅

### Arrêter la BD

```bash
docker-compose down
```

### Supprimer les données persistantes

```bash
docker-compose down -v
```

---

## 🧪 Lancer l'application Spring Boot

### Option 1 : Depuis l'IDE (local)

1. Assurez-vous que Docker Desktop tourne, puis démarrez SQL Server :
   `docker compose up -d sqlserver`
2. Ouvrez `immobilisation_backend_fixed` dans IntelliJ et vérifiez que le fichier `.env`
   local contient `DB_PASSWORD` et `JWT_SECRET` valides.
3. Sélectionnez la configuration partagée `ImmobilisationBackendApplication` et lancez-la.

La configuration IntelliJ charge les secrets depuis `.env`, utilise le profil `dev`,
et remplace `DB_HOST=sqlserver` par `localhost` avec le TLS de développement pour le
SQL Server Docker local. Le fichier `.env` n'est pas copié dans le dépôt. Si l'application
Docker utilise déjà le port 8080, arrêtez-la avec `docker compose stop app` avant de lancer
la version IntelliJ.

### Option 2 : Avec Docker aussi

Exécutez :

```bash
docker-compose up
```

Cela va :
- Builder l'image Spring Boot
- Lancer la BD et l'app
- Exposer l'app sur `http://localhost:8080`

---

## 📊 Accéder à la Base de Données

### Via Management Studio ou Azure Data Studio

- **Serveur** : `localhost,1433`
- **User** : `sa`
- **Password** : valeur de `DB_PASSWORD` dans `.env`
- **Database** : `immobilisations_db`

### Via Docker

```bash
docker exec -it immobilisations-db /opt/mssql-tools/bin/sqlcmd -S localhost -U sa -P "<DB_PASSWORD>"
```

---

## 🔑 Variables d'Environnement

Fichier `.env` contient les credentials Docker. **Ne pas commiter ce fichier.**

Pour changer le mot de passe ou le port, modifiez :
- `docker-compose.yml` (port 1433 → votre port)
- `.env` (credentials)

Les scripts de schéma/seed sont exécutés par `db-seeder` une seule fois par version et
les versions appliquées sont conservées dans `dbo.schema_migrations`. Les bases déjà
initialisées sans cette table sont reconnues par les scripts idempotents puis enregistrées.

Le profil Spring par défaut est `prod`, avec chiffrement SQL activé et validation du
certificat activée. Pour un SQL Server local sans certificat, configurez explicitement
`APP_ENV=dev`, `DB_ENCRYPT=false` et `DB_TRUST_CERT=true` dans `.env`. En production,
utilisez `APP_ENV=prod`, `DB_ENCRYPT=true`, `DB_TRUST_CERT=false`, un `CORS_ALLOWED_ORIGINS`
correspondant au frontend déployé, ainsi que des secrets forts. Le profil `dev` expose
Swagger et active les logs SQL ; ne l’utilisez pas en production.

Les anciennes routes de liste gardent leur format pour compatibilité. Des routes paginées
sont disponibles en ajoutant `/page` (paramètres `page` et `size`, taille maximale 100) :
immobilisations, utilisateurs, fournisseurs, mouvements, cessions, réévaluations,
sessions d’inventaire et journaux d’audit. Exemple : `/api/v1/immobilisations/page?page=0&size=50`.
Les immobilisations par zone ont aussi `/api/v1/immobilisations/geo/{geoCode}/page`.

---

## 🐛 Troubleshooting

**La BD ne démarre pas** → `docker logs immobilisations-db`

**Connexion refusée** → Attendez 30s et vérifiez `docker-compose ps`

**Port 1433 déjà utilisé** → Modifier le port dans `docker-compose.yml` ligne 16
