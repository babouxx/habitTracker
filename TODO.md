# TODO — Habit Tracker v2

Feuille de route pédagogique. Référence complète des décisions techniques : [`Plan de développement – Habit Tracker v2.md`](./Plan%20de%20d%C3%A9veloppement%20%E2%80%93%20Habit%20Tracker%20v2.md).

## Fonctionnement

1. Tu avances tâche par tâche, dans l'ordre (chaque phase dépend de la précédente).
2. Une fois une tâche terminée, tu me la signales — je relis le code (pas juste "ça compile"), je le compare aux critères listés ci-dessous et à la section correspondante du plan.
3. Verdict : **validé**, ou **à revoir avec arguments concrets** (quoi, où, pourquoi ce n'est pas encore ça) — jamais un rejet sans justification.
4. Une tâche validée se coche. On ne passe à la suivante qu'une fois la précédente validée (ou explicitement mise de côté d'un commun accord).

Coche au fur et à mesure : `[ ]` → `[x]`.

---

## Phase 0 — Amorçage

- [x] **0.1 Backend, projet vide qui démarre.** Nouveau `backend/` (tu peux repartir du `pom.xml` actuel ou d'un Spring Initializr) en Java 21, avec au minimum `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `postgresql`, `flyway-core` + `flyway-database-postgresql`. *Fait quand* : `mvn spring-boot:run` démarre sans erreur (même sans entité).
- [x] **0.2 PostgreSQL 17 en local.** Un moyen simple de lancer Postgres 17 en local (Docker `docker run` suffit à ce stade, pas besoin du Compose complet). *Fait quand* : tu peux t'y connecter avec un client SQL.
- [x] **0.3 Mobile, projet vide qui démarre.** `npx create-expo-app` dans `mobile/`, ajout d'Expo Router. *Fait quand* : `npx expo start --web` affiche l'écran par défaut dans le navigateur.

## Phase 1 — Fondations backend (domaine pur)

- [x] **1.1 Moteur de récurrence.** `RecurrenceRule` + `RecurrenceEngine` en Strategy (`DailyStrategy`, `WeeklyStrategy`, `MonthlyFixedDayStrategy`, `MonthlyWeekdayStrategy`, `CustomIntervalStrategy`) — **aucune dépendance Spring/JPA**, fonction pure `occursOn(rule, date) -> boolean`. *Fait quand* : tests unitaires paramétrés couvrant chaque type + les cas limites (année bissextile, 31→30, "5e lundi" absent certains mois, règle de non-report vérifiée par un test négatif explicite).
- [x] **1.2 Entités JPA de base + migrations Flyway.** `User`, `Category`, `Tag`, `RecurrenceRule`, `Task`, `Subtask`, `TaskOccurrence` (schéma détaillé section 4.3 du plan — PK `BIGINT IDENTITY`, `user_id` sur chaque entité, contrainte `UNIQUE(task_id, occurrence_date)`). *Fait quand* : `mvn spring-boot:run` applique les migrations sur la Postgres locale sans erreur, `hibernate.ddl-auto=validate` ne râle pas.
- [x] **1.3 Lecture hybride des occurrences.** `OccurrenceService` : lit les `TaskOccurrence` matérialisées, calcule à la volée (sans écrire) pour les dates hors fenêtre — logique décrite section 6 du plan (juste la lecture ici, pas encore le job Batch qui matérialise). *Fait quand* : test `@DataJpaTest` qui vérifie les deux branches (matérialisée / virtuelle).

## Phase 2 — Authentification

- [x] **2.1 JWT stateless.** `AuthController` (`/api/auth/register`, `/login`, `/refresh`), `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` (stateless, BCrypt), table + entité `RefreshToken` (rotation, hash SHA-256 — section 8 du plan). *Fait quand* : test d'intégration qui couvre les 3 cas — public sans token, protégé sans/avec mauvais token → erreur, protégé avec token valide → accès.

## Phase 3 — GraphQL CRUD Tâches

- [x] **3.1 Schéma + resolvers Task/Subtask/Category/Tag.** Fichiers `.graphqls`, resolvers CRUD, DTO/input validés (Bean Validation). Introspection désactivée hors profil `dev`, limite de profondeur/complexité posée (section 5 et 8 du plan). *Fait quand* : test `@GraphQlTest` par mutation/query exposée (cas nominal + un cas d'erreur), et une requête volontairement trop profonde/complexe est bien rejetée.

## Phase 4 — Habitudes, streak, gel

- [x] **4.1 Entités `Habit`/`HabitEntry` + migrations.** Y compris les colonnes dénormalisées (`current_streak`, `best_streak`, `streak_freeze_stock`, `streak_days_since_last_freeze` — section 4.3 et 7 du plan).
- [x] **4.2 `StreakService`.** Machine à états pure, testée en unitaire pur avec des séquences de jours fait/manqué explicites — cas limites obligatoires : gel consommé à stock 0, gain de gel pile au jour 6, record (`best_streak`) préservé après une rupture. *Fait quand* : ces cas limites ont chacun un test dédié, pas juste un happy path.
- [x] **4.3 GraphQL Habit.** CRUD + `logHabitEntry`.

## Phase 5 — Spring Batch

- [x] **5.1 Job nocturne.** 4 steps (section 6 du plan) : matérialisation fenêtre glissante (`ON CONFLICT DO NOTHING`), clôture des occurrences en retard, détection des habitudes manquées (gel ou cassure), clôture du `DailyScore` de J-1. Bean `Clock` injectable partout où "aujourd'hui" intervient. *Fait quand* : un test Testcontainers qui lance le job deux fois sur la même base et vérifie qu'aucune ligne n'est dupliquée (test d'idempotence — le point le plus important de cette tâche).

## Phase 6 — Scoring

- [x] **6.1 `ScoringService` + `DailyScore` + heatmap.** Formule pondérée configurable (section 7 du plan), query GraphQL `dailyScore`/`heatmap`. *Fait quand* : un jour sans rien de prévu renvoie `null` (pas 0), vérifié par test.

## Phase 7 — Mobile V1

- [x] **7.1 Auth côté client.** Écrans login/register, Apollo Client + `authLink`/`errorLink` codés à la main, access token en mémoire, refresh token en `expo-secure-store`.
- [x] **7.2 Écran "Aujourd'hui".** `CheckableOccurrenceRow` avec mutation optimiste — la coche doit paraître instantanée, sans attendre la réponse serveur.
- [x] **7.3 Écrans Tâches / Habitudes / Listes.**
- [x] **7.4 Heatmap annuelle + détail jour.**
- [x] **7.5 Navigation adaptative.** `AdaptiveShell` : tab bar sur mobile, sidebar sur desktop/tablette (`useBreakpoint`) — mêmes routes, chrome différente. *Fait quand* : testé à la souris/clavier en fenêtre large ET en fenêtre étroite (responsive réellement vérifié, pas supposé).

## Phase 8 — Infra & déploiement

- [x] **8.1 Docker Compose dev.** `infra/compose.yaml` + `compose.dev.yaml`, Dockerfiles backend/mobile-web (section 10 du plan). *Fait quand* : `docker compose up --build` démarre tout depuis zéro.
- [x] **8.2 CI GitHub Actions.** `backend-ci.yml` (tests + Testcontainers), `mobile-ci.yml` (lint/typecheck/jest + `expo export --platform web`).
- [ ] **8.3 Accès réseau + sauvegarde.** Tailscale configuré, sauvegarde PostgreSQL automatisée (`pg_dump` + restic ou équivalent) vers une destination hors serveur principal. *Reste à faire sur ton serveur* : le conteneur de sauvegarde est prêt et la restauration testée, il manque Tailscale et une destination externe (`infra/README.md`).

---

## Backlog (V2+, pas maintenant)

Planning auto (`Goal`→`ScheduleSlot`), drag & drop, push serveur, Caddy si accès public voulu — cf. section 14 du plan. Ne pas anticiper ces tâches tant que la V1 n'est pas bouclée (risque de sur-ingénierie déjà identifié dans le cahier des charges).


## Note perso

- Super productivity => https://super-productivity.com/
    - super inspiration a prendre

- Construction faite
    - suppr le dossier mobile-habitracker et tout mettre directement dans mobile

- Il faut separer 2 choses
    - habitudes => taches repetitive possible de manquer (ce sont eux qui vont avoir tous le systeme de gel de streak etc...)
    - taches => Af faire 1 fois non manquable (repoussable)