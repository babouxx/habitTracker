# infra/

Déploiement Docker Compose (section 10 du plan). Toutes les commandes se lancent depuis la racine du dépôt, avec un `.env` copié de `.env.example`. Le `docker-compose.yml` de la racine est celui de la v1.

## Développement

```bash
cp .env.example .env     # remplacer les CHANGE_ME
docker compose --env-file .env -f infra/compose.yaml -f infra/compose.dev.yaml up --build
```

| Service | Adresse |
|---|---|
| Web | http://localhost:8081 |
| Backend, GraphiQL | http://localhost:8080/graphiql |
| PostgreSQL | localhost:5432 |

## Production

1. Installer Tailscale sur le serveur et sur chaque appareil, puis relever l'adresse du serveur avec `tailscale ip -4`.
2. Dans `.env` : `BIND_ADDRESS` = cette adresse, `CORS_ALLOWED_ORIGINS=http://<adresse>:8081`, `EXPO_PUBLIC_API_URL=http://<adresse>:8080`, et un `RESTIC_REPOSITORY` hors du serveur.
3. Lancer :

```bash
docker compose --env-file .env -f infra/compose.yaml -f infra/compose.prod.yaml up -d --build
```

4. Créer son compte, puis passer `APP_REGISTRATION_ENABLED=false` et relancer `up -d`.

Aucun port n'est ouvert sur Internet, et la base n'est jamais publiée. Le trafic reste chiffré par WireGuard, d'où le HTTP simple sur le réseau Tailscale.

## Sauvegarde

Le conteneur `backup` lance `pg_dump -Fc | restic backup` chaque nuit à 03:00, après le job Batch, puis applique la rétention `--keep-daily 7 --keep-weekly 4 --keep-monthly 6`.

**Le dépôt par défaut `/backups` est un volume local, sur la même machine que la base : il ne protège pas d'une panne du serveur.** En production, `RESTIC_REPOSITORY` doit désigner une autre machine, par exemple `sftp:user@hote:/habittracker`. SFTP demande en plus une clé SSH montée dans le conteneur ; un stockage S3 demande `AWS_ACCESS_KEY_ID` et `AWS_SECRET_ACCESS_KEY`, à ajouter à l'`environment` du service. Sans `RESTIC_PASSWORD`, les sauvegardes sont illisibles : le conserver hors du serveur.

Lancer une sauvegarde à la main :

```bash
docker compose --env-file .env -f infra/compose.yaml exec backup backup.sh
```

Restaurer le dernier instantané :

```bash
docker compose --env-file .env -f infra/compose.yaml exec backup sh -c \
  'restic dump latest habittracker.dump | pg_restore --clean --if-exists -d "$PGDATABASE"'
```
