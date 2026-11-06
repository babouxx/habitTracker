# Streaks, tags, suppressions, archivage et raccourci : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Donner un streak en jours à toutes les habitudes, des tags aux tâches, la suppression des catégories et tags, l'archivage des habitudes et le raccourci `Shift+A`.

**Architecture:** Le rejeu des streaks devient une fonction pure, `StreakReplay`, alimentée par `HabitService`. L'archivage repose sur une table de périodes, et le titre des tâches sur un parseur pur. Le client Expo suit l'API, avec une variante `.web.ts` pour ce qui diffère sur le web, comme `token-storage`.

**Tech Stack:** Java 21, Spring Boot 4, Spring for GraphQL, Flyway, PostgreSQL 17, JUnit 5, AssertJ, Testcontainers ; Expo, Apollo Client, Jest.

**Spec:** `docs/superpowers/specs/2026-11-06-streaks-tags-archivage-design.md`

## Global Constraints

- Prérequis tâches 6 à 10 : Node installé (`nvm install lts`, puis `nvm use lts`), puis `npm ci` dans `mobile/`.
- Prérequis backend : `JAVA_HOME` doit viser `C:\Program Files\Java\jdk-21.0.12`. La valeur actuelle, `D:\Program Files\Java\jdk-21.0.11`, n'existe plus et fait échouer `mvn`.
- Backend : `mvn test` sans Docker pour les `*Test`, `mvn verify` avec Docker pour les `*IT`, depuis `backend/`.
- Mobile : `npx tsc --noEmit`, `npx expo lint` et `npm test`, depuis `mobile/`.
- Les ids exposés passent par `GlobalId`, et les lectures sont filtrées par `userId`.
- Les messages visibles par l'utilisateur sont en français, ceux de la spec sont repris mot pour mot.
- Commits en français, au format `domaine : description`.
- Les migrations existantes ne sont jamais modifiées.

## Review Focus

- **Archivage le jour d'une coche :** un jour réussi puis archivé garde son +1. Test dans la tâche 1.
- **Semaine touchée par un archivage :** une habitude « N fois par semaine » archivée en milieu de semaine n'est pas pénalisée pour cette semaine. Test dans la tâche 1.
- **Première semaine partielle :** une première saisie un samedi pour un objectif de 3 par semaine ne compte pas comme une semaine manquée. Test dans la tâche 1.
- **Casse et accents des tags :** `#Santé` réutilise `santé`, et un tag long de plus de 100 caractères reste du texte. Tests dans la tâche 4.
- **Raccourci avec Verr. Maj ou clavier AZERTY :** `Shift+A` fonctionne quelle que soit la casse rapportée et la disposition. Test dans la tâche 9.

---

### Task 1: Rejeu pur des streaks

**Files:**
- Create: `backend/src/main/java/com/baboux/perso/habittracker/habit/StreakReplay.java`
- Test: `backend/src/test/java/com/baboux/perso/habittracker/habit/StreakReplayTest.java`

**Interfaces:**
- Consumes: `DayOutcome`, `HabitEntryStatus`
- Produces:

```java
final class StreakReplay {
    record Input(LocalDate today, Map<LocalDate, HabitEntryStatus> statuses,
                 Predicate<LocalDate> due, Predicate<LocalDate> archived,
                 boolean passesWithoutEntry, Integer timesPerWeek) {}
    static List<DayOutcome> outcomes(Input input);
}
```

Règles, dans l'ordre chronologique depuis la première saisie (liste vide sans saisie) :

- `DONE` donne `DONE`, même un jour non prévu, archivé ou aujourd'hui.
- Un jour archivé sans `DONE` est neutre, comme `SKIPPED`.
- Avec `timesPerWeek == null` : un jour prévu, passé et non réussi donne `MISSED`, sauf `passesWithoutEntry` sans saisie, qui donne `DONE`.
- Avec `timesPerWeek != null` : aucun `MISSED` par jour. Après le dimanche d'une semaine terminée sous N réussites, un seul `MISSED`. Pas de pénalité pour la semaine en cours, pour une semaine contenant un jour archivé, ni pour la première semaine si la première saisie n'est pas un lundi. Un jour passé sans saisie avec `passesWithoutEntry` compte comme réussi.

- [ ] **Step 1: Écrire les tests**

Dans `StreakReplayTest`, un cas par ligne, avec des outcomes attendus explicites (`today` = mercredi `2026-03-18`, lundi = `2026-03-16`) :

```java
@Test void sansSaisieRienARejouer() // statuses vides -> []
@Test void lesJoursNonPrevusSontNeutres() // lun/mer/ven, DONE lun 9 et mer 11, rien mar 10 -> [DONE, DONE, ...]
@Test void unJourPrevuManqueCompte() // DONE lun 9, rien mer 11 -> [DONE, MISSED, ...]
@Test void unJourFaitHorsPrevuAjouteUn() // DONE mar 10 hors prévu -> DONE
@Test void aujourdhuiSansSaisieNePenalisePas() // dernier jour absent de la liste
@Test void aujourdhuiFaitCompte() // DONE le 18 -> DONE en dernier
@Test void unJourSauteEstNeutre() // SKIPPED -> rien
@Test void auPlusSansSaisieEstReussi() // passesWithoutEntry, jour prévu passé -> DONE
@Test void unJourArchiveSansSaisieEstNeutre()
@Test void unJourReussiPuisArchiveGardeSonPlusUn()
@Test void semaineSousNDonneUnSeulManque() // N=3, lun et mar de la semaine du 2 mars pleine, semaine du 9 : 2 DONE -> [..., DONE, DONE, MISSED]
@Test void semaineAtteinteNeDonneAucunManque()
@Test void chaqueJourReussiEnPlusDeNCompte() // N=2, 3 DONE -> 3 DONE
@Test void semaineEnCoursNePenalisePas()
@Test void semaineAvecJourArchiveNePenalisePas()
@Test void premiereSemainePartielleNePenalisePas() // N=3, première saisie samedi 7 mars -> [DONE] sans MISSED
@Test void premiereSemaineCommenceeUnLundiPenalise() // N=3, 1 DONE lundi 2 mars -> [DONE, MISSED, ...]
```

- [ ] **Step 2: Vérifier l'échec**

Run: `mvn -q test -Dtest=StreakReplayTest`
Expected: échec de compilation, `StreakReplay` introuvable.

- [ ] **Step 3: Implémenter `StreakReplay`**

Classe finale sans dépendance Spring, avec constructeur privé.

- [ ] **Step 4: Vérifier le succès**

Run: `mvn -q test -Dtest=StreakReplayTest`
Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/baboux/perso/habittracker/habit/StreakReplay.java backend/src/test/java/com/baboux/perso/habittracker/habit/StreakReplayTest.java
git commit -m "backend : rejeu pur des streaks en jours"
```

### Task 2: Streak pour toutes les habitudes

**Files:**
- Modify: `backend/src/main/java/com/baboux/perso/habittracker/habit/HabitService.java`
- Modify: `backend/src/main/java/com/baboux/perso/habittracker/habit/Habit.java`
- Modify: `backend/src/main/java/com/baboux/perso/habittracker/batch/NightlyMaintenance.java`
- Test: `backend/src/test/java/com/baboux/perso/habittracker/batch/NightlyMaintenanceJobIT.java`
- Test: `backend/src/test/java/com/baboux/perso/habittracker/habit/HabitGraphQlIT.java`

**Interfaces:**
- Consumes: `StreakReplay.outcomes(Input)`
- Produces: `public boolean HabitService.occursByRule(Habit habit, LocalDate date)`, et `isDueOn` s'appuie dessus.

- [ ] **Step 1: Adapter les tests du job**

Dans `NightlyMaintenanceJobIT` (aujourd'hui = dimanche `2026-03-15`) :

- Renommer `completedWeekCountsOnceInTheStreak` en `everyDoneDayOfAWeeklyHabitCounts` : deux `DONE` dans une semaine close et objectif 2, `streakOf` vaut 2.
- Renommer `failedWeekBreaksTheStreakInWeeks` en `aFailedWeekCostsOneFreezeOrResets`, avec `streakOf` attendu à 0 sans gel, et le `DONE` de la semaine en cours compté à 1 s'il existe.
- Ajouter `habitOnChosenDaysGetsAStreak` : règle `WEEKLY` lun/mer/ven, `DONE` sur les jours prévus, `streakOf` vaut leur nombre.
- Ajouter `missedChosenDayWritesAMissedLine` : un jour prévu la veille sans saisie écrit `MISSED`, ou `FROZEN` avec un gel.
- Ajouter `rerunningTheJobKeepsTheSameStreak` : deux passages, même `current_streak`, `best_streak` et `streak_freeze_stock`.

- [ ] **Step 2: Vérifier l'échec**

Run: `mvn -q verify -Dit.test=NightlyMaintenanceJobIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL sur les nouveaux tests.

- [ ] **Step 3: Brancher `StreakReplay`**

- `Habit.tracksStreak()` est supprimée.
- `refreshStreak` construit `Input` : `statuses` depuis `findByHabitIdOrderByEntryDate`, `due` = `occursByRule`, `archived` = `date -> false` jusqu'à la tâche 3.
- `dailyOutcomes` et `weeklyOutcomes` sont supprimées.
- `NightlyMaintenance.closeHabitDays` : pour chaque habitude, si elle n'est pas « N fois par semaine » et qu'elle était due la veille, `closeDay` écrit la ligne sans toucher au streak. Puis `refreshStreak(habit, today)` pour toutes. C'est ce recalcul qui reprend l'existant au premier passage.

- [ ] **Step 4: Vérifier le succès**

Run: `mvn -q verify`
Expected: BUILD SUCCESS, y compris `HabitGraphQlIT`. Ajuster seulement les attentes qui comptaient en semaines.

- [ ] **Step 5: Commit**

```bash
git add backend/src
git commit -m "backend : streak en jours pour toutes les habitudes"
```

### Task 3: Archivage côté backend

**Files:**
- Create: `backend/src/main/resources/db/migration/V14__habit_archive_period.sql`
- Create: `backend/src/main/java/com/baboux/perso/habittracker/habit/HabitArchivePeriod.java`
- Create: `backend/src/main/java/com/baboux/perso/habittracker/habit/HabitArchivePeriodRepository.java`
- Modify: `habit/Habit.java`, `habit/HabitRepository.java`, `habit/HabitService.java`, `controller/HabitGraphQlController.java`
- Modify: `backend/src/main/resources/graphql/habit.graphqls`
- Test: `habit/HabitArchiveIT.java`, `schema/HabitSchemaIT.java`, `batch/NightlyMaintenanceJobIT.java:168`

**Interfaces:**
- Consumes: `StreakReplay.Input.archived`
- Produces, dans `HabitService` :

```java
public List<HabitView> list(Long userId, boolean archived);
public HabitView archive(Long userId, Long habitId);
public HabitView restore(Long userId, Long habitId);
public HabitView archivedByName(Long userId, String name);  // null si aucune
```

GraphQL : `Habit.archived`, `habits(archived: Boolean = false)`, `archivedHabitByName(name)`, `archiveHabit(id)`, `restoreHabit(id)`. `isActive` disparaît du type et de `UpdateHabitInput`.

- [ ] **Step 1: Écrire `HabitArchiveIT`**

Sur le modèle de `HabitGraphQlIT` (`@IntegrationTest`, `FixedClockConfig.TODAY`) :

```java
@Test void archivedHabitLeavesTheListAndToday()
@Test void archivedListShowsIt()
@Test void archivedHabitIsSkippedByTheNightlyJobAndTheScore()
@Test void restoreBringsBackStreakFreezesAndHistory()
@Test void archivedDaysAreNeutralAfterRestore() // streak 5 et 2 gels, 10 jours archivés : streak 5 et 2 gels
@Test void twoArchivePeriodsAreBothNeutral()
@Test void archivingTwiceIsANoOp()
@Test void restoringAnActiveHabitIsANoOp()
@Test void archivedByNameIgnoresCaseAndExtraSpaces() // "  LIRE  le   soir " trouve "Lire le soir"
@Test void archivedByNameReturnsTheMostRecentlyArchived()
@Test void archivedByNameReturnsNullForAnActiveHabit()
@Test void archivedByNameDoesNotSeeAnotherUser()
@Test void archiveOfAnotherUsersHabitIsNotFound()
```

Dans `HabitSchemaIT`, remplacer l'attente `is_active` et ajouter `habit_archive_period` à la liste des tables. Dans `NightlyMaintenanceJobIT:168`, remplacer l'`UPDATE ... is_active` par l'insertion d'une période ouverte.

- [ ] **Step 2: Vérifier l'échec**

Run: `mvn -q verify -Dit.test=HabitArchiveIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL, champs GraphQL inconnus.

- [ ] **Step 3: Écrire la migration**

```sql
CREATE TABLE habit_archive_period (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    habit_id    BIGINT NOT NULL REFERENCES habit (id) ON DELETE CASCADE,
    archived_on DATE   NOT NULL,
    restored_on DATE,
    CHECK (restored_on IS NULL OR restored_on >= archived_on)
);
CREATE UNIQUE INDEX uq_habit_archive_period_open ON habit_archive_period (habit_id) WHERE restored_on IS NULL;

INSERT INTO habit_archive_period (habit_id, archived_on)
SELECT id, CURRENT_DATE FROM habit WHERE NOT is_active;

ALTER TABLE habit DROP COLUMN is_active;
```

- [ ] **Step 4: Implémenter le service et l'API**

- `Habit.archived` : `@Formula("exists(select 1 from habit_archive_period p where p.habit_id = id and p.restored_on is null)")`. Après `archive` et `restore`, `flush` puis `EntityManager.refresh(habit)`, sinon la valeur renvoyée est périmée.
- `HabitRepository.findAllActiveWithRule` et `isDueOn` excluent les habitudes archivées. `dueOn` et le score en héritent.
- `findArchivedForUser(userId)` joint la période ouverte, triée par `archived_on` puis `id` décroissants. `archivedByName` compare `name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT)` sur cette liste et renvoie la première.
- `refreshStreak` remplit `archived` avec les périodes de l'habitude : `archived_on` inclus, `restored_on` exclu, ouverte sans borne.
- `restore` ferme la période à `today`, puis appelle `refreshStreak`.
- `archive` et `restore` utilisent `findForUpdate`, et ne font rien si l'état est déjà le bon.

- [ ] **Step 5: Vérifier le succès**

Run: `mvn -q verify`
Expected: BUILD SUCCESS.

- [ ] **Step 6: Commit**

```bash
git add backend/src
git commit -m "backend : archivage des habitudes, jours archivés neutres"
```

### Task 4: Tags dans le titre et sur la modification

**Files:**
- Create: `backend/src/main/java/com/baboux/perso/habittracker/task/TaskTitleParser.java`
- Create: `backend/src/main/java/com/baboux/perso/habittracker/category/TagPalette.java`
- Modify: `task/TaskService.java`, `category/CategoryService.java`, `resources/graphql/task.graphqls`
- Test: `task/TaskTitleParserTest.java`, `task/TaskGraphQlIT.java`

**Interfaces:**
- Produces:

```java
public final class TaskTitleParser {
    public record ParsedTitle(String title, List<String> tags) {}
    public static ParsedTitle parse(String raw);
}
public final class TagPalette { static String colorAt(int index); }  // #3155D4 #1F8A4C #C2570C #C62F2F #7A3FC4 #0E7C86
// CategoryService
@Transactional public Set<Tag> findOrCreateTags(Long userId, List<String> names);
```

GraphQL : `UpdateTaskInput.tagIds: [ID!]`, `null` ou absent laisse les tags inchangés, `[]` les retire.

- [ ] **Step 1: Écrire `TaskTitleParserTest`**

```java
assertThat(parse("Courir #sport #santé")).isEqualTo(new ParsedTitle("Courir", List.of("sport", "santé")));
assertThat(parse("Réviser le C#")).isEqualTo(new ParsedTitle("Réviser le C#", List.of()));
assertThat(parse("#urgent Payer le loyer")).isEqualTo(new ParsedTitle("Payer le loyer", List.of("urgent")));
assertThat(parse("#sport #Sport Courir")).isEqualTo(new ParsedTitle("Courir", List.of("sport")));
assertThat(parse("#sport")).isEqualTo(new ParsedTitle("", List.of("sport")));
assertThat(parse("Voir #a-b_1 ok")).isEqualTo(new ParsedTitle("Voir ok", List.of("a-b_1")));
assertThat(parse("Prix #1!").tags()).isEmpty();
assertThat(parse("Long #" + "a".repeat(101)).tags()).isEmpty();
assertThat(parse("  sans   tag ").title()).isEqualTo("sans   tag");
```

Sans tag, le titre est seulement rogné. Avec des tags, les espaces autour des tags retirés sont réduits.

- [ ] **Step 2: Vérifier l'échec**

Run: `mvn -q test -Dtest=TaskTitleParserTest`
Expected: échec de compilation.

- [ ] **Step 3: Implémenter le parseur**

Motif : `(?<=^|\s)#([\p{L}\p{N}_-]{1,100})(?=\s|$)`.

- [ ] **Step 4: Compléter `TaskGraphQlIT`**

```java
@Test void createTaskReadsTagsFromTheTitle()
@Test void aKnownTagIsReusedIgnoringCase() // tag "santé" existant, "#Santé" : même id, écriture d'origine
@Test void anUnknownTagIsCreatedWithAPaletteColor()
@Test void titleTagsAddToTagIds()
@Test void aTitleMadeOfTagsIsRefused() // message "Cette tâche n'a pas de titre"
@Test void updatingTheTitleDoesNotReadTags()
@Test void updateTaskReplacesTags()
@Test void updateTaskWithEmptyTagIdsClearsThem()
@Test void updateTaskWithoutTagIdsKeepsThem()
@Test void updateTaskRefusesAnotherUsersTag()
```

- [ ] **Step 5: Brancher `TaskService`**

`create` appelle `TaskTitleParser.parse`, lève `InvalidInputException("Cette tâche n'a pas de titre")` si le titre est vide, et additionne `findOrCreateTags` et `ownedTags`. `findOrCreateTags` compare sur `TagRepository.findByUserIdOrderByName` en ignorant la casse, et colore avec `TagPalette.colorAt(nombre de tags existants + rang)`. `update` remplace les tags si `input.tagIds() != null`.

- [ ] **Step 6: Vérifier le succès**

Run: `mvn -q verify`
Expected: BUILD SUCCESS.

- [ ] **Step 7: Commit**

```bash
git add backend/src
git commit -m "backend : tags dans le titre et à la modification des tâches"
```

### Task 5: Suppression des catégories et des tags

**Files:**
- Create: `backend/src/main/resources/db/migration/V15__deletable_categories.sql`
- Modify: `category/CategoryService.java`, `category/CategoryRepository.java`, `category/TagRepository.java`, `controller/CategoryGraphQlController.java`, `resources/graphql/category.graphqls`
- Test: `category/CategoryGraphQlIT.java`, `schema/HabitSchemaIT.java:48`

**Interfaces:**
- Produces, dans `CategoryService` :

```java
public void deleteCategory(Long userId, Long id);
public void deleteTag(Long userId, Long id);
public Map<Long, Integer> categoryUsage(Collection<Long> ids);
public Map<Long, Integer> tagUsage(Collection<Long> ids);
```

GraphQL : `Category.usageCount`, `Tag.usageCount`, `deleteCategory(id)`, `deleteTag(id)`, ces deux dernières renvoyant `true`.

- [ ] **Step 1: Écrire `CategoryGraphQlIT`**

```java
@Test void deletingACategoryKeepsItsTasksAndHabits() // category null ensuite
@Test void deletingATagRemovesItFromItsTasks()
@Test void usageCountsTasksAndHabitsIncludingArchived()
@Test void usageIgnoresDeletedTasks()
@Test void tagUsageCountsTasks()
@Test void closedScoresDoNotChange() // ligne daily_score identique après suppression
@Test void deletingAnotherUsersCategoryIsNotFound()
@Test void deletingAnotherUsersTagIsNotFound()
```

Dans `HabitSchemaIT:48`, retirer `habit_tag`.

- [ ] **Step 2: Vérifier l'échec**

Run: `mvn -q verify -Dit.test=CategoryGraphQlIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Écrire la migration**

```sql
ALTER TABLE task  DROP CONSTRAINT task_category_id_fkey,
                  ADD CONSTRAINT task_category_id_fkey FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL;
ALTER TABLE habit DROP CONSTRAINT habit_category_id_fkey,
                  ADD CONSTRAINT habit_category_id_fkey FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL;
DROP TABLE habit_tag;
```

- [ ] **Step 4: Implémenter le service et l'API**

Comptage par `JdbcTemplate` ou `@Query` groupée, exposé par `@BatchMapping(typeName = "Category", field = "usageCount")` et son pendant `Tag`. Les tâches supprimées (`archived_at` non nul) ne comptent pas, les habitudes archivées si. Suppression après contrôle `findByIdAndUserId`, sinon `NotFoundException`.

- [ ] **Step 5: Vérifier le succès**

Run: `mvn -q verify`
Expected: BUILD SUCCESS.

- [ ] **Step 6: Commit**

```bash
git add backend/src
git commit -m "backend : suppression des catégories et des tags"
```

### Task 6: Confirmation et suppressions dans Listes

**Files:**
- Create: `mobile/src/lib/confirm.ts`, `mobile/src/lib/confirm.web.ts`, `mobile/src/lib/confirm.test.ts`
- Modify: `mobile/src/lib/operations.ts`, `mobile/src/lib/types.ts`, `mobile/src/app/(app)/(tabs)/lists.tsx`

**Interfaces:**
- Consumes: `deleteCategory`, `deleteTag`, `usageCount`
- Produces: `confirmAction(message: string, confirmLabel: string): Promise<boolean>`, `DELETE_CATEGORY`, `DELETE_TAG`, `Category.usageCount`, `Tag.usageCount`.

- [ ] **Step 1: Écrire `confirm.test.ts`**

Avec `jest.spyOn(Alert, 'alert')`, le bouton `confirmLabel` résout `true`, `Annuler` résout `false`.

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- confirm`
Expected: FAIL, module introuvable.

- [ ] **Step 3: Implémenter**

`confirm.ts` utilise `Alert.alert`, `confirm.web.ts` utilise `window.confirm`. Dans `lists.tsx`, un `Button kind="danger"` « Supprimer » par catégorie et par tag, avec ces messages exacts :

- sans usage : `` `Supprimer « ${name} » ?` ``
- catégorie : `` `${n} éléments garderont leur contenu, sans catégorie.` ``
- tag : `` `Ce tag sera retiré de ${n} tâches.` ``

Mutations avec `refetchQueries: ['Categories', 'Tasks', 'Today', 'Habits']`. Le `PALETTE` local reste pour les créations de cet écran.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : suppression des catégories et des tags"
```

### Task 7: Sélection de tags sur les tâches

**Files:**
- Create: `mobile/src/components/tag-picker.tsx`
- Modify: `mobile/src/lib/operations.ts`, `mobile/src/lib/types.ts`, `mobile/src/app/(app)/task/new.tsx`, `mobile/src/app/(app)/task/[id].tsx`

**Interfaces:**
- Consumes: `CATEGORIES` (renvoie les tags), `UpdateTaskInput.tagIds`
- Produces: `TagPicker({ tags: Tag[]; selectedIds: string[]; onChange: (ids: string[]) => void })`, `Task.tags: Tag[]`.

- [ ] **Step 1: Ajouter `tags { id name color }` aux fragments de tâche et à `Task`**

- [ ] **Step 2: Créer `TagPicker`**

Une `Chip` par tag, `#nom`, sélection multiple. Rien si aucun tag.

- [ ] **Step 3: Brancher les écrans**

`task/new.tsx` envoie `tagIds`. `task/[id].tsx` appelle `update({ tagIds })` à chaque changement. Dans `task/new.tsx`, l'aide du champ Titre est `Écris #tag pour ajouter un tag`.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : sélection de tags sur les tâches"
```

### Task 8: Archivage et streaks dans l'app

**Files:**
- Create: `mobile/src/app/(app)/habit/archived.tsx`, `mobile/src/lib/labels.test.ts`
- Modify: `mobile/src/lib/labels.ts`, `mobile/src/lib/operations.ts`, `mobile/src/lib/types.ts`, `mobile/src/app/(app)/(tabs)/habits.tsx`, `mobile/src/app/(app)/habit/[id].tsx`, `mobile/src/app/(app)/habit/new.tsx`

**Interfaces:**
- Consumes: `confirmAction`, `archiveHabit`, `restoreHabit`, `habits(archived)`, `archivedHabitByName`
- Produces: `ARCHIVE_HABIT`, `RESTORE_HABIT`, `ARCHIVED_HABITS`, `ARCHIVED_HABIT_BY_NAME`, `Habit.archived`.

- [ ] **Step 1: Écrire `labels.test.ts`**

```ts
expect(streakBadge({ currentStreak: 12, timesPerWeek: null })).toBe('12 jours de suite');
expect(streakBadge({ currentStreak: 1, timesPerWeek: 3 })).toBe('1 jour de suite');
expect(streakBadge({ currentStreak: 0, timesPerWeek: null })).toBeUndefined();
```

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- labels`
Expected: FAIL.

- [ ] **Step 3: Implémenter**

- `streakBadge` selon le test, avec le 🔥 retiré. La signature ne garde que `currentStreak`, et le détail d'habitude n'affiche plus `semaine(s)`.
- `isActive` disparaît du client.
- `habits.tsx` : lien `` `Archivées (${n})` `` en bas de l'écran, masqué si `n === 0`, vers `/habit/archived`.
- `archived.tsx` : liste avec un bouton « Ressortir » par habitude.
- `habit/[id].tsx` : « Mettre en pause » devient « Archiver », et retourne à la liste.
- `habit/new.tsx` : avant `createHabit`, `client.query` sur `ARCHIVED_HABIT_BY_NAME`, avec `fetchPolicy: 'network-only'`. Sur une correspondance, `` confirmAction(`Une habitude archivée s'appelle « ${name} ». La ressortir ?`, 'Ressortir') `` : oui appelle `restoreHabit` puis revient, non crée l'habitude. Une erreur de la requête remonte au formulaire, et l'habitude n'est pas créée.
- Toutes ces mutations rafraîchissent `['Today', 'Habits', 'ArchivedHabits']`.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : archivage des habitudes et streak en jours"
```

### Task 9: Raccourci `Shift+A`

**Files:**
- Create: `mobile/src/lib/shortcuts.ts`, `mobile/src/lib/shortcuts.test.ts`, `mobile/src/hooks/use-new-task-shortcut.ts`, `mobile/src/hooks/use-new-task-shortcut.web.ts`
- Modify: `mobile/src/app/(app)/(tabs)/_layout.tsx`

**Interfaces:**
- Produces:

```ts
type ShortcutEvent = { key: string; shiftKey: boolean; ctrlKey: boolean; altKey: boolean; metaKey: boolean; repeat: boolean; targetTag?: string; targetEditable?: boolean };
export function isNewTaskShortcut(event: ShortcutEvent): boolean;
export function useNewTaskShortcut(): void;
```

- [ ] **Step 1: Écrire `shortcuts.test.ts`**

```ts
const base = { key: 'A', shiftKey: true, ctrlKey: false, altKey: false, metaKey: false, repeat: false };
expect(isNewTaskShortcut(base)).toBe(true);
expect(isNewTaskShortcut({ ...base, key: 'a' })).toBe(true);   // Verr. Maj
expect(isNewTaskShortcut({ ...base, shiftKey: false })).toBe(false);
expect(isNewTaskShortcut({ ...base, ctrlKey: true })).toBe(false);
expect(isNewTaskShortcut({ ...base, altKey: true })).toBe(false);
expect(isNewTaskShortcut({ ...base, metaKey: true })).toBe(false);
expect(isNewTaskShortcut({ ...base, repeat: true })).toBe(false);
expect(isNewTaskShortcut({ ...base, targetTag: 'INPUT' })).toBe(false);
expect(isNewTaskShortcut({ ...base, targetTag: 'TEXTAREA' })).toBe(false);
expect(isNewTaskShortcut({ ...base, targetEditable: true })).toBe(false);
```

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- shortcuts`
Expected: FAIL.

- [ ] **Step 3: Implémenter**

Comparer `event.key`, jamais `event.code` : sur AZERTY, `KeyA` est la touche Q. `use-new-task-shortcut.web.ts` écoute `keydown` sur `document` et fait `router.push('/task/new')`. `use-new-task-shortcut.ts` ne fait rien. Le hook est appelé dans `AdaptiveShell`.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : raccourci Shift+A pour créer une tâche"
```

### Task 10: Vérification sur le web et documents

**Files:**
- Modify: `docs/Cahier des charges – Habit Tracker.md`, `Plan de développement – Habit Tracker v2.md`, `docs/superpowers/specs/2026-11-06-identite-guichet-design.md`, `TODO.md`, `backend/src/test/README.md`

- [ ] **Step 1: Lancer l'app**

Run: `docker compose --env-file .env -f infra/compose.yaml -f infra/compose.dev.yaml up --build`
Expected: web sur `http://localhost:8081`.

- [ ] **Step 2: Parcourir tous les parcours de la spec, section 8**

`#tag` en saisie rapide, sélection de tags, suppression avec confirmation, archivage, reprise par le nom, lien `Archivées`, `Shift+A` hors et dans un champ. Tout écart repart dans la tâche concernée.

- [ ] **Step 3: Mettre à jour les documents**

- Cahier : retirer les écarts levés en 13.2, corriger 4.2 (streak pour toutes les habitudes), 3.1 (tags), 4.1 (archivage à la place de la pause), 8 (`HabitArchivePeriod`, plus de `habit_tag`).
- Plan : marquer l'arbitrage n°10 comme remplacé, et ajouter un arbitrage daté du 2026-11-06 pour les streaks en jours et l'archivage.
- Spec Guichet : retirer `4 semaines de suite` et `sem.`, et ajouter le bouton « Archiver » au détail d'habitude.
- `TODO.md` : ajouter la phase « Streaks, tags et archivage », cochée.
- `backend/src/test/README.md` : ajouter `StreakReplayTest`, `HabitArchiveIT`, `TaskTitleParserTest`, `CategoryGraphQlIT`.

- [ ] **Step 4: Commit**

```bash
git add docs "Plan de développement – Habit Tracker v2.md" TODO.md backend/src/test/README.md
git commit -m "documentation : streaks, tags et archivage livrés"
```
