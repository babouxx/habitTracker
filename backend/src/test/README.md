# Tests backend — écrits à l'avance (TDD)

Chaque tâche backend du `TODO.md` (phases 1 à 6) a ses tests. Ils sont écrits **avant** le code : ils fixent le
comportement attendu (critères "Fait quand" du TODO + règles du plan de développement).

## Workflow

Tu peux adapter un test si le contrat te semble mauvais, mais la modification doit être justifiée à la relecture.

```bash
mvn test      # unitaires (*Test) : rapides, sans Docker
mvn verify    # + intégration (*IT) : Testcontainers PostgreSQL 17, Docker Desktop doit tourner
```

## Correspondance tâche → tests

| Tâche | Tests | Type |
|---|---|---|
| 1.1 Moteur de récurrence | `recurrence/RecurrenceEngineTest`, `recurrence/RecurrenceRuleTest` | unitaire pur |
| 1.2 Entités + Flyway | `schema/CoreSchemaIT` | `@DataJpaTest` + Postgres |
| 2.1 JWT | `security/AuthFlowIT` | `@SpringBootTest` + MockMvc |
| 3.1 GraphQL CRUD | `task/TaskGraphQlIT`, `graphql/GraphQlHardeningIT`, `graphql/GraphQlIntrospectionDevIT` | `@SpringBootTest` + `/graphql` |
| 4.1 Habit/HabitEntry | `schema/HabitSchemaIT` | `@DataJpaTest` + Postgres |
| 4.2 StreakService | `habit/StreakServiceTest` | unitaire pur |
| 4.3 GraphQL Habit | `habit/HabitGraphQlIT` | `@SpringBootTest` + `/graphql` |
| 5.1 Job nocturne | `batch/NightlyMaintenanceJobIT` | `@SpringBootTest` + Spring Batch |
| 6.1 Scoring | `scoring/ScoreCalculatorTest`, `scoring/ScoringGraphQlIT` | unitaire + `/graphql` |
| Hors TODO : Ma journée | `today/TodayGraphQlIT` | `@SpringBootTest` + `/graphql` |

## Principes

- **Les tests d'intégration sont en boîte noire** : ils passent par le SQL du plan §4.3 (`support/TestDatabase`),
  par HTTP (`/api/auth/**`) ou par GraphQL (`/graphql`). Tu es libre de nommer tes entités, services et resolvers
  comme tu veux.
- **Les tests unitaires imposent des noms** (ce qui est inévitable) : le contrat exact (classes, signatures, règles)
  figure dans la javadoc en tête de chaque classe de test.
- **"Aujourd'hui" est figé** au 2026-03-15 (Europe/Paris) par `support/FixedClockConfig` : le code de production
  doit lire la date via un bean `Clock` injecté, jamais `LocalDate.now()` sans argument.

## Décisions prises dans les tests (à valider en relecture)

- Récurrence mensuelle "le 31" : dans un mois plus court, la date est **ramenée au dernier jour du mois**
  (30 avril, 28/29 février). Un "5e lundi" absent du mois ne produit **aucune** occurrence ce mois-là.
- `days_of_week` en numérotation ISO (lundi = 1 … dimanche = 7).
- Une ressource d'un autre utilisateur répond `NOT_FOUND` (et pas `FORBIDDEN`), pour ne pas révéler son existence.
- `deleteTask` fait une suppression douce (`archived_at`), conformément au plan §4.3.
- Les tâches récurrentes et les occurrences ont été retirées (plan §12.9) : `OccurrenceServiceIT` est supprimé, et les tests
  qui en dépendaient dans `CoreSchemaIT`, `TaskGraphQlIT`, `ScoringGraphQlIT` et `NightlyMaintenanceJobIT` sont réécrits.
- `logHabitEntry(done: false)` sur le jour courant retire la coche sans casser la série de la veille : c'est le batch
  qui détecte les jours manqués. La ligne étant supprimée, la mutation renvoie alors `null` : son type est `HabitEntry`, pas `HabitEntry!`.
- Refresh token réutilisé → toute la famille de tokens est révoquée (détection de vol, plan §8).
- Pour 3.1 et 4.3, le TODO parle de `@GraphQlTest` : on a préféré des tests d'intégration sur `/graphql`, qui ne
  dépendent que du schéma et vérifient en plus la sécurité et l'isolation entre utilisateurs. Tu peux ajouter des
  `@GraphQlTest` avec mocks en complément si tu veux isoler un resolver.
