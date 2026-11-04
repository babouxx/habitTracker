# Plan de développement – Habit Tracker v2

2026-09-18 · Synthèse Claude, à partir de 7 propositions déléguées (architecture globale, backend GraphQL/Batch, schéma PostgreSQL, client Expo, sécurité, infra Docker/CI, stratégie de tests) et du [Cahier des charges – Habit Tracker.md](./Cahier%20des%20charges%20%E2%80%93%20Habit%20Tracker.md).

## 0. Méthode

Ce plan a été construit en déléguant la conception détaillée de chaque sous-système à un agent spécialisé, avec pour consigne explicite de ne produire qu'une proposition (aucune modification de fichier). Plusieurs propositions se contredisaient sur des points structurants — normal, chaque agent ne voyait que son domaine. La section **12** liste chaque contradiction et l'arbitrage retenu, avec la justification. Le reste du document présente le plan déjà arbitré, pas les options brutes.

---

## 1. Décisions actées (rappel)

| Sujet | Décision |
|---|---|
| Frontend | **Un seul client** : React Native + Expo, build Web activé, pour couvrir desktop/tablette/mobile depuis une seule codebase. Pas de frontend Angular séparé. |
| Occurrences récurrentes | **Hybride** : job Spring Batch nocturne matérialise une fenêtre glissante (J+30), calcul à la volée au-delà / avant le premier passage du job. |
| Portée du code | **Nouveau monorepo**, backend v1 actuel remplacé (réutilisé seulement comme référence ponctuelle, ex. `Recurrence.occursOn`). |
| API | **GraphQL** (remplace le REST v1) — choix pédagogique assumé. |
| Auth | **JWT stateless** dès la V1, évolution future vers OAuth envisagée. |
| Stack | Spring Boot / **Java 21** / Spring Data JPA / **Spring Batch** / Spring Security, **PostgreSQL 17**, Docker Compose, monorepo backend/mobile/infra. |

---

## 2. Principes directeurs (structurent toutes les décisions ci-dessous)

1. **Le job Batch nocturne est le seul écrivain des occurrences/entrées dérivées d'une règle.** Aucune query GraphQL n'écrit en base comme effet de bord. Seules les mutations explicites (cocher, éditer) écrivent en dehors du batch.
2. **Package par domaine métier (feature), pas par couche.** On bannit le pattern "un contrôleur pour tout" du v1.
3. **V1 = zéro code de planning automatique.** `Goal` existe en CRUD minimal ; `ScheduleSlot` n'existe pas encore en base (cf. §12.6).
4. **Flyway dès le premier commit**, remplace `ddl-auto: update`.
5. **Chaque entité métier porte un `user_id`** dès la V1, même mono-utilisateur — condition pour ne pas re-designer le schéma au passage multi-utilisateur.
6. **Proportionnalité** : à chaque choix, préférer l'outil dont la complexité correspond au besoin réel d'un projet solo pédagogique, pas à un contexte SaaS multi-tenant à grande échelle.

---

## 3. Structure du monorepo

```
habitTracker/
├── backend/                      # Spring Boot / Java 21 / Maven
│   ├── src/main/java/com/habittracker/
│   │   ├── config/                # Security, GraphQl, Batch, Clock (bean injectable, testabilité)
│   │   ├── common/                 # BaseEntity, erreurs GraphQL, CurrentUser
│   │   ├── security/                # JwtService, JwtAuthenticationFilter, AuthController (/api/auth/**)
│   │   ├── user/  category/  task/  recurrence/  occurrence/  habit/  goal/  scoring/  today/
│   │   └── batch/                  # NightlyMaintenanceJob + steps
│   ├── src/main/resources/graphql/  # *.graphqls par domaine
│   ├── src/main/resources/db/migration/  # Flyway V1__..., V2__...
│   └── Dockerfile
├── mobile/                        # Expo Router (mobile + web)
│   ├── app/                        # (auth)/, (app)/today,tasks,habits,lists,stats,settings
│   ├── src/{components,graphql,hooks,stores,theme}/
│   └── Dockerfile.web              # export web -> nginx statique
├── infra/
│   ├── compose.yaml + compose.dev.yaml + compose.prod.yaml
│   ├── postgres-backup/            # pg_dump + restic + cron
│   └── README.md
├── .github/workflows/{backend-ci.yml, mobile-ci.yml}
└── docs/adr/                       # décisions versionnées (Flyway, hybride occurrences, Category vs Tag, etc.)
```

Chaque module backend (`task/`, `habit/`, `scoring/`...) a sa propre sous-structure `domain / repository / service / graphql` — monolithe modulaire "package by feature", naturel avec GraphQL (les resolvers sont orientés domaine).

---

## 4. Modèle de données (arbitré)

### 4.1 Vue d'ensemble des entités

`User`, `UserAvailability`, `Category` (1 par Task/Habit), `Tag` (N-N libre), `RecurrenceRule` (immuable/versionnée), `Task`, `Subtask`, `TaskOccurrence`, `Habit`, `HabitEntry`, `HabitStreakLog` (journal d'audit), `Goal` (CRUD seul en V1), `DailyScore`, `RefreshToken`.

`ScheduleSlot` **n'est pas créé en V1** (cf. §12.6).

### 4.2 Clés primaires

**`BIGINT GENERATED ALWAYS AS IDENTITY`** en interne (jointures/index légers, chunking Spring Batch naturel) — **mais l'`id` exposé en GraphQL est une chaîne opaque** (encodage type+PK, style Relay) pour ne pas exposer le volume de lignes/l'ordre de création à un client. Ça réconcilie performance interne et non-énumérabilité externe (cf. §12.1).

### 4.3 Schéma condensé (types clés)

```sql
CREATE EXTENSION IF NOT EXISTS citext;
CREATE EXTENSION IF NOT EXISTS btree_gist;   -- réservé pour ScheduleSlot en V2

CREATE TABLE app_user (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email CITEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    theme TEXT NOT NULL DEFAULT 'system' CHECK (theme IN ('light','dark','system')),
    timezone TEXT NOT NULL DEFAULT 'Europe/Paris',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE refresh_token (              -- ajouté en synthèse, cf. §12.5
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash TEXT NOT NULL,             -- SHA-256, jamais le token en clair
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE category (                   -- 1 catégorie par Task/Habit — cf. §12.2
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name TEXT NOT NULL, color TEXT NOT NULL,
    UNIQUE (user_id, name)
);

CREATE TABLE tag (                        -- étiquetage libre N-N
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name TEXT NOT NULL, color TEXT NOT NULL,
    UNIQUE (user_id, name)
);
CREATE TABLE task_tag (task_id BIGINT REFERENCES task(id) ON DELETE CASCADE, tag_id BIGINT REFERENCES tag(id) ON DELETE CASCADE, PRIMARY KEY (task_id, tag_id));
CREATE TABLE habit_tag (habit_id BIGINT REFERENCES habit(id) ON DELETE CASCADE, tag_id BIGINT REFERENCES tag(id) ON DELETE CASCADE, PRIMARY KEY (habit_id, tag_id));

CREATE TYPE recurrence_type AS ENUM ('DAILY','WEEKLY','MONTHLY','CUSTOM');
CREATE TABLE recurrence_rule (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    type recurrence_type NOT NULL,
    interval_days INT CHECK (interval_days > 0),
    days_of_week SMALLINT[],
    month_day SMALLINT, month_week_ordinal SMALLINT, month_week_day SMALLINT,
    start_date DATE NOT NULL, end_date DATE, occurrence_count INT,
    superseded_by_id BIGINT REFERENCES recurrence_rule(id),   -- versionnement, jamais de mutation en place
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TYPE priority AS ENUM ('LOW','MEDIUM','HIGH','URGENT');
CREATE TYPE task_status AS ENUM ('TODO','IN_PROGRESS','DONE','CANCELLED');
CREATE TABLE goal (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name TEXT NOT NULL, priority priority NOT NULL DEFAULT 'MEDIUM',
    time_constraints JSONB, estimated_duration_minutes INT,
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE task (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    title TEXT NOT NULL, description TEXT,
    priority priority NOT NULL DEFAULT 'MEDIUM', status task_status NOT NULL DEFAULT 'TODO',
    due_at TIMESTAMPTZ, estimated_duration_minutes INT,
    recurrence_rule_id BIGINT REFERENCES recurrence_rule(id),
    goal_id BIGINT REFERENCES goal(id), category_id BIGINT REFERENCES category(id),
    archived_at TIMESTAMPTZ,             -- soft delete, jamais de CASCADE sur l'historique
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE subtask (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id BIGINT NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    title TEXT NOT NULL, done BOOLEAN NOT NULL DEFAULT false, position INT NOT NULL DEFAULT 0
);

CREATE TYPE occurrence_status AS ENUM ('PENDING','DONE','MISSED','SKIPPED');  -- pas de POSTPONED, cf. §12.3
CREATE TABLE task_occurrence (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id BIGINT NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    recurrence_rule_id BIGINT REFERENCES recurrence_rule(id),  -- capture la version qui a généré la ligne
    user_id BIGINT NOT NULL REFERENCES app_user(id),           -- dénormalisé pour la vue "Aujourd'hui"
    occurrence_date DATE NOT NULL, status occurrence_status NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (task_id, occurrence_date)     -- pierre angulaire de l'idempotence du batch
);

CREATE TYPE habit_tracking_type AS ENUM ('BINARY','QUANTITATIVE','SCALE');
CREATE TABLE habit (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name TEXT NOT NULL, category_id BIGINT REFERENCES category(id), goal_id BIGINT REFERENCES goal(id),
    recurrence_rule_id BIGINT REFERENCES recurrence_rule(id),
    tracking_type habit_tracking_type NOT NULL,
    target_value NUMERIC(10,2), unit TEXT, scale_min SMALLINT, scale_max SMALLINT,
    current_streak INT NOT NULL DEFAULT 0, best_streak INT NOT NULL DEFAULT 0,
    streak_freeze_stock SMALLINT NOT NULL DEFAULT 0 CHECK (streak_freeze_stock BETWEEN 0 AND 2),
    streak_days_since_last_freeze SMALLINT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TYPE habit_entry_status AS ENUM ('DONE','MISSED','SKIPPED','FROZEN');
CREATE TYPE habit_entry_source AS ENUM ('USER','SYSTEM_MISSED','SYSTEM_FREEZE');
CREATE TABLE habit_entry (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    habit_id BIGINT NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES app_user(id),
    entry_date DATE NOT NULL, status habit_entry_status NOT NULL, source habit_entry_source NOT NULL DEFAULT 'USER',
    value NUMERIC(10,2), note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (habit_id, entry_date)
);

CREATE TABLE daily_score (
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    score_date DATE NOT NULL,
    global_score NUMERIC(5,2) CHECK (global_score BETWEEN 0 AND 100),  -- NULL = jour neutre (rien de prévu)
    category_breakdown JSONB NOT NULL DEFAULT '{}',
    computed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, score_date)
);
```

### 4.4 Index prioritaires

| Table | Index | Sert à |
|---|---|---|
| `task_occurrence` | `UNIQUE(task_id, occurrence_date)` | idempotence du batch |
| `task_occurrence` | `(user_id, occurrence_date)` | vue "Aujourd'hui" |
| `habit_entry` | `UNIQUE(habit_id, entry_date)` | heatmap par habitude |
| `daily_score` | PK `(user_id, score_date)` | heatmap annuelle + agrégations, aucun index de plus nécessaire |
| `task` | `(user_id, status)`, `(user_id, due_at)` | listes/tri |
| `recurrence_rule` | `(end_date)` | requête du batch (règles actives) |

### 4.5 Migrations Flyway (`backend/src/main/resources/db/migration/`)

Une table (ou petit groupe cohérent) par fichier : `V1__extensions.sql`, `V2__app_user.sql`, `V3__refresh_token.sql`, `V4__category_and_tag.sql`, `V5__recurrence_rule.sql`, `V6__goal.sql`, `V7__task_and_subtask.sql`, `V8__task_occurrence.sql`, `V9__habit_and_habit_entry.sql`, `V10__daily_score.sql`, `V11__habit_streak_log.sql`. `hibernate.ddl-auto` passe de `update` à `validate`.

---

## 5. API GraphQL (structurant, pas exhaustif)

**Types clés** : `Task`, `Subtask`, `RecurrenceRule`, `TaskOccurrence` (+ champ dérivé `materialized: Boolean!`), `Habit`, `HabitEntry`, `Goal`, `Category`, `Tag`, `DailyScore`, `TodayView`, `AuthPayload`. Union/interface `DailyItem` (implémentée par `TaskOccurrence` et `HabitEntry`) pour que "Aujourd'hui" et la heatmap n'aient pas à distinguer les deux types partout.

**Queries** : `me`, `today(date)`, `tasks(filter, page)`, `task(id)`, `occurrences(from, to, taskId)` (résolveur hybride matérialisé + à la volée), `habits`, `habit(id)`, `goals`, `categories`, `dailyScore(date)`, `heatmap(year)`. Pagination style Relay (`edges`/`pageInfo`) dès la V1.

**Mutations** : `createTask`/`updateTask`/`deleteTask`, `addSubtask`/`toggleSubtask`, `markOccurrenceStatus(id, status)` (changement de statut seul — pas d'édition champ-par-champ d'une occurrence en V1, cf. §12.4), `createHabit`/`updateHabit`, `logHabitEntry(habitId, date, done|value, note)`, `createGoal`/`updateGoal`, `createCategory`, `createTag`. `register`/`login`/`refresh` sortis du schéma GraphQL vers un contrôleur REST dédié `/api/auth/**` (public), plus simple à sécuriser au niveau HTTP.

**Erreurs** : `DataFetcherExceptionResolver` centralisé → `extensions.code` (`NOT_FOUND`, `VALIDATION`, `UNAUTHENTICATED`, `FORBIDDEN`), jamais de stack trace brute.

**Durcissement dès la V1** : limite de profondeur (8-10) et de complexité (~200) via les instrumentations natives `graphql-java` ; introspection/GraphiQL désactivés hors profil `dev` ; `DataLoader` (`@BatchMapping`) sur les relations à risque N+1 (Task→Subtask, Task→Category) — ajouté quand un N+1 est mesuré, pas préventivement.

---

## 6. Job Spring Batch nocturne

Un seul `Job` (`nightlyMaintenanceJob`), déclenché par `@Scheduled(cron="0 30 2 * * *", zone="Europe/Paris")` via `JobLauncher`, `spring.batch.job.enabled=false` pour ne pas s'auto-lancer au démarrage. Toute logique de date utilise un bean `Clock` injectable (testabilité) et dérive le "jour" du fuseau de l'utilisateur, jamais de `LocalDate.now()`/`CURRENT_DATE` brut.

1. **`habitMissDetectionStep`** — pour chaque habitude `DAILY` active sans `HabitEntry` la veille : consomme un gel si `streak_freeze_stock > 0` (insère une ligne `FROZEN`/`SYSTEM_FREEZE`), sinon casse le streak (`best_streak = GREATEST(best_streak, current_streak)` puis reset) et insère une ligne `MISSED`/`SYSTEM_MISSED`.
2. **`dailyScoreClosingStep`** — calcule et upsert `DailyScore` pour J-1 (jour désormais clos et immuable).
3. **`occurrenceMaterializationStep`** (chunk-oriented) — pour chaque `RecurrenceRule` active, calcule les dates manquantes sur `[aujourd'hui, aujourd'hui+30]` et **`INSERT ... ON CONFLICT (task_id, occurrence_date) DO NOTHING`**. Idempotence garantie par la contrainte DB, pas par la logique applicative.
4. **`missedOccurrenceClosingStep`** — clôture en `MISSED` les `TaskOccurrence` `PENDING` dont la date est passée (jamais celles déjà `DONE`/`SKIPPED`).

**Cohérence avec le scoring/heatmap** : `DailyScore` et la heatmap ne lisent **que** des lignes matérialisées. Un jour hors fenêtre = "pas de donnée" (`null`), jamais un score à 0.

**Occurrence virtuelle touchée par l'utilisateur** (au-delà de J+30) : le service la matérialise à la demande (`INSERT ... ON CONFLICT DO NOTHING` puis `UPDATE`) avant d'écrire un statut non-`PENDING` — jamais d'écriture sur du virtuel pur.

---

## 7. Streak, gel de streak, scoring

**Périmètre V1** (cf. roadmap §11 du cahier) : streak et gel ne s'appliquent qu'aux habitudes `BINARY` + `DAILY`. Les types `QUANTITATIVE`/`SCALE` sont modélisables (CRUD, `HabitEntry.value`) dès la V1 pour ne pas fermer la porte, mais n'alimentent pas encore le streak — c'est un report V2 explicite du cahier, pas une question ouverte.

**Mécanique du gel** : `streak_days_since_last_freeze` s'incrémente à chaque jour réussi ; à 6, +1 gel (plafond 2) et le compteur repart à 0 ; il repart aussi à 0 si le streak casse. Ça évite qu'un gel déjà consommé "réapparaisse" simplement parce que le streak courant est encore ≥ un multiple de 6 (piège classique à couvrir en test).

**Lecture vs écriture** : colonnes dénormalisées sur `habit` = source de vérité en lecture (O(1), affiché en permanence). Écriture : entrée du jour même → mise à jour incrémentale directe (verrou `SELECT ... FOR UPDATE`) ; entrée a posteriori (backfill un jour passé) → recalcul complet depuis l'historique (`recomputeStreakFromHistory`, aussi utilisé comme outil d'audit/test).

**Score journalier** (formule, le cahier §12 la laissait ouverte) :
```
score_item = 1 (fait) | 0 (manqué) | fraction de sous-tâches complétées
poids_item = priorityWeight(priorité) × categoryWeight(catégorie)   -- configurables via @ConfigurationProperties
DailyScore.global = Σ(score_item × poids_item) / Σ(poids_item) × 100
Si Σ(poids_item) == 0 → score = null (jour neutre)
```
Items comptés V1 : occurrences de tâches récurrentes du jour + tâches ponctuelles à échéance ce jour + entrées d'habitudes `DAILY`. Malus tâche en retard : désactivé par défaut (`scoring.overdue-penalty.enabled=false`), activable sans migration.

---

## 8. Sécurité

**Auth** : `POST /api/auth/register` (désactivable après le premier compte via `app.registration.enabled`), `/login`, `/refresh`, `/logout`. JWT HS256, claims minimalistes (`sub`, `iat`, `exp`, `roles` en prévision du multi-user). **Access token 15 min + refresh token avec rotation** (table `refresh_token`, hash SHA-256, rotation à chaque refresh, détection de vol basique si un token déjà utilisé revient). BCrypt (force 10-12) pour les mots de passe.

**GraphQL** : profondeur max 8-10, complexité max ~200 (instrumentations natives `graphql-java`), introspection/GraphiQL désactivés hors `dev`, `DataFetcherExceptionResolver` sans fuite de détails d'implémentation, `@PreAuthorize` sur les resolvers sensibles en prévision du multi-tenant.

**CORS** : liste blanche explicite via `CORS_ALLOWED_ORIGINS` (jamais `*`) — seule l'origine web Expo (dev + prod) est concernée, le mobile natif n'est pas soumis à CORS. Pas de cookies cross-site (JWT en header `Authorization`) → pas de CSRF à gérer.

**Secrets** : `.env` gitignoré + `.env.example` committé en placeholders ; `JWT_SECRET` généré une fois (`openssl rand -base64 48`), jamais dans git ; `application.yml` sans fallback de mot de passe en clair (doit refuser de démarrer si la variable manque).

**Rate limiting** : Bucket4j in-memory (pas de Redis) sur `/api/auth/login` et `/graphql`.

**Actuator** : `management.endpoints.web.exposure.include=health` seulement, `/actuator/**` protégé.

**Accès réseau** : **Tailscale par défaut** (réseau privé WireGuard entre le serveur et les appareils, pas de port public ouvert, pas de surface d'attaque Internet). Reverse proxy public gardé en réserve documentée (cf. §12.7) si un accès sans client VPN devient nécessaire.

**Check-list V1 (nécessaire)** : JWT + refresh rotation, BCrypt, `user_id` partout, DTOs/inputs GraphQL validés (Bean Validation), CORS liste blanche, limites GraphQL, secrets hors repo, rate limiting basique, Actuator restreint. **Reporté (V2+)** : rotation de clés JWT/JWKS, audit logs, 2FA, OAuth complet, rate limiting distribué, WAF.

---

## 9. Client Expo (mobile + web)

**Routeur** : Expo Router (file-based), un seul jeu de routes — seule la *chrome* de navigation change selon la largeur d'écran (`Tabs` en bas sur mobile, `SidebarTabBar` custom sur desktop/tablette ≥1024px via un hook `useBreakpoint`). Pas de split-view master-detail en V1.

**Client GraphQL** : **Apollo Client** (cache normalisé, `optimisticResponse` indispensable pour la coche "1 tap" perçue comme instantanée, meilleure doc pour un premier contact GraphQL que urql/Relay) + GraphQL Code Generator pour les types/hooks typés à partir du schéma backend.

**Auth côté client** : access token JWT en mémoire (jamais persisté), refresh token dans `expo-secure-store` (Keychain/Keystore natif ; sur web, compromis assumé et documenté — retombe sur du stockage navigateur). `authLink` + `errorLink` Apollo codés à la main (exercice pédagogique) pour attacher le Bearer token et rejouer les requêtes après refresh.

**État** : Apollo cache pour tout l'état serveur ; **Zustand** (uniquement) pour `authStore` et `uiStore` — pas de Redux, disproportionné ici.

**Écrans V1** : Auth (login/register), **Ma journée** (écran par défaut, coche 1-tap + score du jour + ajout rapide), Tâches (Toutes/À venir/En retard/Détail/Création), Habitudes (Liste avec streak visible, Détail avec heatmap individuelle et gestion des gels, Création), Listes/Projets, Stats (heatmap annuelle, détail jour au clic), Réglages.

**Composants transverses** : `CheckableOccurrenceRow` (le cœur du produit — retour haptique + micro-animation), `StreakBadge`, `YearHeatmap`/`DayCell` (grille de `View`s, pas de SVG), `RecurrencePicker` (partagé Task/Habit), `AdaptiveShell`.

**Risques Expo Web à surveiller** : pas de hover/focus natif (à ajouter explicitement), `expo-secure-store` moins sûr sur web, pas de SSR (flash de layout bref possible), toute lib RN n'a pas de build web (vérifier avant d'ajouter une dépendance).

---

## 10. Infra & déploiement

**Docker Compose** : pattern base + overrides — `infra/compose.yaml` + `compose.dev.yaml` / `compose.prod.yaml` (via `-f`). Services : `db` (postgres:17-alpine, pas de port publié en prod), `backend`, `mobile-web` (export Expo statique servi par nginx), `backup` (dédié, `restart: unless-stopped`). Secrets via `.env` gitignoré en dev, fichiers `secrets:` Compose montés en `/run/secrets/*` en prod.

**Sauvegarde** : conteneur `backup` avec cron interne, `pg_dump -Fc` nocturne (après le job Batch, ex. 03h) puis **restic** vers une destination hors site (SFTP vers une 2e machine, ou objet S3-compatible) — dédup + chiffrement + rétention native (`--keep-daily 7 --keep-weekly 4 --keep-monthly 6`), plus formateur qu'un script de rotation maison.

**CI (GitHub Actions)**, deux workflows avec `paths:` filters : `backend-ci.yml` (Maven, tests unitaires/tranche rapides d'abord, puis intégration Testcontainers, Jacoco avec seuil par package) ; `mobile-ci.yml` (lint/typecheck/jest + `expo export --platform web` comme garde-fou). Build+push d'image uniquement sur merge `main`, pas de CD automatique (déploiement manuel documenté sur le serveur perso).

**Accès réseau** : Tailscale par défaut (cf. §8). Si accès public un jour nécessaire : **Caddy** (pas Traefik, cf. §12.7), config quasi zéro, HTTPS automatique.

**Job Batch** : tourne dans le conteneur `backend` lui-même (pas de conteneur dédié — aucun bénéfice à l'échelle d'une instance unique). `TZ=Europe/Paris` fixé explicitement sur le conteneur, cohérent avec `zone` sur `@Scheduled`.

---

## 11. Stratégie de tests

**Pyramide** : ~60% unitaires purs (JUnit 5 + Mockito, zéro Spring — moteur de récurrence, streak/gel, formule de score) ; ~30% tests par tranche (`@DataJpaTest`, `@GraphQlTest`, tests de Step Batch isolés) ; ~10% intégration bout-en-bout (`@SpringBootTest` + Testcontainers PostgreSQL 17 — auth JWT + query protégée, exécution complète du job Batch, un scénario métier de bout en bout).

**Points à très haute exigence** : idempotence du job Batch (le lancer deux fois ne doit rien dupliquer — testé sur vraie Postgres via Testcontainers), machine à états streak/gel (séquences de jours fait/manqué explicites, cas limites : gel à 0, gel à 2, gain pile au jour 6), requêtes d'agrégation de score (testées contre vraie Postgres, pas H2, pour les pièges de troncature de date/timezone).

**Testcontainers** : conteneur `postgres:17` partagé (`withReuse(true)`) entre les classes d'intégration via une classe de base commune. Bean `Clock` injectable partout où "aujourd'hui" intervient — condition pour tester la fenêtre glissante et le batch de façon déterministe.

**Couverture** : pas de seuil global arbitraire type 80% partout. Seuil élevé (90%+) restreint aux packages `service`/`domain`/`recurrence`/`scoring`/`streak` via les règles de scope Jacoco par package ; seuil global bas mais réel (60-70%) sur l'ensemble ; DTO/config exclus du calcul.

---

## 12. Arbitrages tranchés (contradictions entre agents, résolues en synthèse)

| # | Désaccord | Arbitrage retenu | Pourquoi |
|---|---|---|---|
| 1 | UUID (agent backend) vs `BIGINT IDENTITY` (agent DB) en PK | `BIGINT IDENTITY` en interne + `id` GraphQL opaque encodé | Perf/jointures/chunking Batch (DB) réconciliés avec la non-énumérabilité externe (sécurité) sans sacrifier l'un des deux |
| 2 | Category en FK unique (DB) vs N-N fusionnée avec Tag (backend) | **Category = FK unique**, **Tag = N-N séparée** | Le cahier décrit des "catégories suggérées" pour la comparaison de score par catégorie (§6.2) — une tâche dans 2 catégories casserait l'agrégation sans double-comptage. Tag reste libre et multi-valeur pour l'étiquetage transverse (§7 backlog) |
| 3 | `occurrence_status` avec `POSTPONED`+`SKIPPED` (DB) vs `PENDING/DONE/MISSED` seuls (backend, argumentant la règle de non-report) | `PENDING/DONE/MISSED/SKIPPED`, **sans `POSTPONED`** | La règle de non-report (§3 du cahier) exclut le report d'une occurrence récurrente — `POSTPONED` n'a de sens que pour `ScheduleSlot` (V2). `SKIPPED` est gardé : c'est une action utilisateur explicite ("je saute cette occurrence"), distincte de `MISSED` (détecté par le système), et ne contredit pas la règle |
| 4 | Éditer une occurrence champ-par-champ (question ouverte, agent backend) | **Non en V1** — `markOccurrenceStatus` (changement de statut seul) | Le MVP (§11 du cahier) ne l'exige pas ; l'édition à la Google Calendar reste possible en V2 sans changement de schéma (FK directe déjà en place) |
| 5 | Table `refresh_token` absente du schéma SQL alors que l'agent sécurité l'exige | **Ajoutée** en synthèse | Sans cette table, la recommandation sécurité (rotation de refresh token) n'est pas implémentable — lacune de coordination entre agents, comblée ici |
| 6 | `ScheduleSlot` créé "en dormant" dès la V1 (agents architecture + DB) vs reporté entièrement à une migration V2 (agent backend) | **Reporté à V2**, aucune table créée en V1 | Le cahier lui-même identifie la sur-ingénierie de la planification comme risque n°1 en V1 (§12). Un schéma inutilisé (avec contrainte `EXCLUDE`/`gist`) à maintenir/comprendre/valider en CI sans aucun consommateur est un coût sans bénéfice tant que l'algorithme n'existe pas |
| 7 | Traefik (agent infra, argumentant le côté Docker-natif/labels) vs Tailscale d'abord + Caddy en réserve (agent sécurité, argumentant l'absence de bénéfice de Traefik pour une topologie à un seul service) | **Tailscale par défaut**, **Caddy** (pas Traefik) en réserve documentée si accès public nécessaire | Usage mono-utilisateur : éliminer l'exposition publique bat toute optimisation de reverse proxy. Si un jour un accès public est voulu, la topologie (1 backend + 1 build web statique) n'exploite aucun des avantages de Traefik (routage dynamique multi-service) — cohérent avec le principe de proportionnalité déjà retenu pour ce projet |
| 8 | Semantique streak/gel sur habitudes à fréquence hebdomadaire (question ouverte, 2 agents) | **Remplacé par le n°10** — à l'origine, streak/gel scopés à `BINARY` + `DAILY` uniquement | Le cahier ne demandait que le "suivi binaire" au MVP |
| 9 | Tâches récurrentes (§2, §4.3, §6) vs habitudes (arbitrage utilisateur, 2026-11-04) | **Une tâche ne se répète pas.** `task_occurrence` et la matérialisation sont supprimées (V13), la récurrence ne sert plus qu'aux habitudes. Une tâche a une échéance (date, fin de mois, fin d'année) et un rappel | Habitude = répétitive, manquable, avec streak. Tâche = une fois, non manquable, repoussable |
| 10 | Objectifs d'habitude et fréquence (arbitrage utilisateur, 2026-11-04) | `goal_type` : `BINARY`, `AT_LEAST`, `AT_MOST`, `DURATION`. `times_per_week` : N jours réussis dans la semaine, le streak se compte alors en semaines. Streak étendu à tous les objectifs, quotidiens ou N par semaine. Pour `AT_MOST`, un jour sans saisie est réussi | Le suivi chiffré passe en V1 à la demande de l'utilisateur |
| 11 | Rappels (arbitrage utilisateur, 2026-11-04) | Notification locale sur téléphone, section Rappels de "Ma journée" sur le web. Pas de push serveur | Fonctionne sans service externe |

---

## 13. Points encore ouverts (à ta discrétion, non bloquants pour démarrer)

- **Notifications push** (Expo Notifications) : confirmé comme fonctionnalité à garder (cahier §7), mais aucun agent n'a détaillé l'implémentation — hors périmètre V1 de toute façon.
- **Cache Redis** : explicitement "à trancher" dans le cahier (§9.2) — aucun agent n'en a eu besoin pour la V1 (Bucket4j in-memory suffit pour le rate limiting), à réévaluer seulement si un besoin de cache de calcul apparaît réellement (heatmap/score coûteux) — pas avant.
- **Accès public sans VPN** (partage avec un tiers) : Caddy documenté en réserve (§12.7) mais pas configuré tant que le besoin n'est pas concret.

---

## 14. Roadmap (reprise du cahier, avec repère d'implémentation)

- **V1 (ce plan)** : tout ce qui précède — CRUD tâches/habitudes, vue Aujourd'hui, streak+gel (binaire/quotidien), scoring+heatmap, auth JWT, app Expo mobile+web, Docker Compose + Tailscale.
- **V2** : `Goal` → `ScheduleSlot` (algo glouton, table créée à ce moment), drag & drop, suivi quantitatif des habitudes (streak étendu), notifications, éventuellement Caddy si accès public voulu.
- **V3** : optimisation du placement, stats avancées, intégration calendrier externe, export/import, API publique documentée.
- **V4** : multi-utilisateur (le schéma est déjà prêt via `user_id` partout), apprentissage des habitudes réelles, widgets natifs, offline complet.
