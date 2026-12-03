# Initialisation du compte administrateur

Aucun compte ni mot de passe de démonstration n'est inclus dans le dépôt. Créez
le premier administrateur avec le profil ponctuel `bootstrap-admin`.

1. Configurez les secrets de la base (`DB_PASSWORD`, `APP_DB_PASSWORD` et
   `JWT_SECRET`) dans un fichier local non versionné. Utilisez des valeurs
   distinctes et aléatoires.
2. Créez un fichier protégé `.env.bootstrap` avec ces variables, ainsi que
   `BOOTSTRAP_ADMIN_EMAIL` et `BOOTSTRAP_ADMIN_PASSWORD` (16 caractères minimum).
3. Lancez les migrations et la base, puis créez l'administrateur sans démarrer
   le serveur HTTP :

   ```powershell
   docker compose up -d sqlserver db-seeder
   docker compose --env-file .env.bootstrap run --rm -e APP_ENV=bootstrap-admin app
   ```

   Pour le mode de développement, utilisez les deux fichiers Compose :

   ```powershell
   docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d sqlserver db-seeder
   docker compose -f docker-compose.yml -f docker-compose.dev.yml --env-file .env.bootstrap run --rm -e APP_ENV=bootstrap-admin app
   ```
4. Supprimez `.env.bootstrap` après l'opération, puis démarrez l'application.

Le bootstrap échoue si un administrateur existe déjà. En production, utilisez
`APP_ENV=prod` et ne déployez jamais `docker-compose.dev.yml`.
