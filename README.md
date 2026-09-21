# HabitTracker

Application personnelle de gestion de tâches + suivi d'habitudes + planning intelligent, self-hosted, à but pédagogique.

**Le projet est en cours de réécriture (v2).** Avant de toucher au code, lire dans l'ordre :
1. [`Cahier des charges – Habit Tracker.md`](./Cahier%20des%20charges%20%E2%80%93%20Habit%20Tracker.md) — besoins fonctionnels et techniques.
2. [`Plan de développement – Habit Tracker v2.md`](./Plan%20de%20d%C3%A9veloppement%20%E2%80%93%20Habit%20Tracker%20v2.md) — architecture, modèle de données, arbitrages techniques.
3. [`TODO.md`](./TODO.md) — feuille de route tâche par tâche, à suivre pour l'implémentation.

**État actuel du dépôt :**
- `backend/`, `frontend-angular/` : **v1**, une première itération simple (Spring Boot REST + Angular) qui sert de référence ponctuelle mais sera remplacée — voir §13 du cahier des charges pour son état exact.
- `mobile/`, `infra/` : squelettes vides pour la v2 (React Native/Expo, Docker Compose) — voir leur README respectif et `TODO.md` phase 0.

Stack cible v2 : Spring Boot / Java 21 / GraphQL / Spring Batch / PostgreSQL 17 (backend), React Native + Expo avec support Web (client unique mobile/tablette/desktop), Docker Compose.

---

## v1 (legacy, encore fonctionnelle en l'état)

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
