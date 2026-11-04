# HabitTracker

Application personnelle de gestion de tâches + suivi d'habitudes + planning intelligent, self-hosted, à but pédagogique.

La v2 couvre le périmètre V1 du plan. Documents de référence :
1. [`Cahier des charges – Habit Tracker.md`](./Cahier%20des%20charges%20%E2%80%93%20Habit%20Tracker.md) : besoins.
2. [`Plan de développement – Habit Tracker v2.md`](./Plan%20de%20d%C3%A9veloppement%20%E2%80%93%20Habit%20Tracker%20v2.md) : architecture et arbitrages.
3. [`TODO.md`](./TODO.md) : feuille de route.

## Démarrer

```bash
cp .env.example .env     # remplacer les CHANGE_ME, JWT_SECRET : openssl rand -base64 48
docker compose --env-file .env -f infra/compose.yaml -f infra/compose.dev.yaml up --build
```

L'application web est sur http://localhost:8081. Déploiement et sauvegarde : [`infra/README.md`](./infra/README.md).

**Contenu du dépôt :**
- `backend/` : Spring Boot 4, Java 21, GraphQL, Spring Batch, PostgreSQL 17.
- `mobile/` : client unique Expo pour iOS, Android et web, voir [`mobile/README.md`](./mobile/README.md).
- `infra/` : Docker Compose et sauvegarde.
- `frontend-angular/`, `docker-compose.yml` à la racine : reliquats de la v1, non maintenus.

---

## v1 (legacy, encore fonctionnelle en l'état)

- `backend/` : Spring Boot + PostgreSQL
- `frontend-angular/` : application Angular
- `docker-compose.yml` : service PostgreSQL, backend, frontend et mobile

## Prérequis

- Java 21+
- Maven
- Node.js 18+
- Docker / Docker Compose

## Démarrage rapide

Depuis la racine du projet :

```bash
docker compose up --build
```

Cela démarre :
- PostgreSQL
- le backend Spring Boot
- le frontend Angular
- le service mobile (si présent)

## Accès

- API backend : http://localhost:8080/api
- Frontend Angular : http://localhost:4200

## Lancement local sans Docker

### Backend

```bash
cd backend
mvn spring-boot:run
```

### Frontend

```bash
cd frontend-angular
npm install
npm run start
```

## Base de données

Le backend utilise PostgreSQL.
Dans `backend/src/main/resources/application.yml`, la connexion est configurée via :
- `DB_HOST`
- `DB_PORT`
- `DB_NAME`
- `DB_USER`
- `DB_PASSWORD`

Avec Docker Compose, ces variables sont définies automatiquement.

### Données de test

Le backend contient un initialiseur Java (`DataInitializer`) qui peuple la base avec des données de démonstration à la première exécution si la base est vide.

## Endpoints exemples

- `GET /api/lists`
- `POST /api/lists`
- `GET /api/tasks`
- `POST /api/tasks`
- `GET /api/occurrences/{YYYY-MM-DD}`
- `GET /api/score/{YYYY-MM-DD}`

## Notes

- Le projet est en développement initial.
- Les prochaines étapes peuvent inclure : validation, DTOs, tests, authentification, et endpoints complets pour les sous-tâches, rappels et récurrences.
