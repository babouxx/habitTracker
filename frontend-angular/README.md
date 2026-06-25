# HabitTracker Angular

Frontend Angular pour consommer l'API Spring Boot du backend.

## Installation

```bash
cd frontend-angular
npm install
```

## Lancement local

```bash
npm run start
```

L'application sera disponible sur :

- http://localhost:4200

## Build de production

```bash
npm run build
```

## Avec Docker Compose

Depuis la racine du projet :

```bash
docker compose up --build frontend-angular
```

Puis ouvre :

- http://localhost:4200

## Notes

- Le frontend consomme le backend disponible sur http://localhost:8080.
- Si le backend tourne en local hors Docker, vérifie que le backend est bien démarré avant de lancer le frontend.
