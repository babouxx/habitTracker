# HabitTracker

Ce dépôt contient une application full-stack de gestion d'habitudes :
- `backend/` : Spring Boot + PostgreSQL
- `frontend-angular/` : application Angular
- `docker-compose.yml` : service PostgreSQL, backend, frontend et mobile

## Prérequis

- Java 17+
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
