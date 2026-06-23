# HabitTracker (scaffold)

Ce dépôt contient un scaffold minimal pour le backend Spring Boot + PostgreSQL décrit dans la spécification.

Démarrage (Docker Compose):

  docker compose up --build

Le backend sera exposé sur http://localhost:8080/api

Endpoints exemples:
  GET /api/lists
  POST /api/lists
  GET /api/tasks
  POST /api/tasks
  GET /api/occurrences/{YYYY-MM-DD}
  GET /api/score/{YYYY-MM-DD}

Notes:
- Il s'agit d'un scaffold initial. Les modèles et controllers sont réduits pour démarrer rapidement. Prochaine étape: ajouter validation, DTOs, tests, authentification et endpoints complets pour sous-tâches/rappels/récurrence.
