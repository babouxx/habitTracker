# Streaks, tags, suppressions, archivage et raccourci

Date : 2026-11-06. Statut : en attente de relecture.

## 1. Objectif

Cinq évolutions indépendantes, demandées après la mise à jour du cahier des charges :

1. Toutes les habitudes ont un streak, compté en jours.
2. Les tâches reçoivent des tags, y compris en les écrivant dans le titre.
3. Catégories et tags se suppriment depuis l'app.
4. Une habitude s'archive au lieu de se mettre en pause.
5. `Shift+A` ouvre la création d'une tâche.

Super Productivity reste une source d'inspiration générale : aucune autre de ses fonctionnalités n'est reprise ici.

**Ordre de réalisation** : lot 1, lot 4, lot 2, lot 3, lot 5. Le lot 4 suit le lot 1 parce qu'il touche au même calcul. L'ensemble passe avant l'identité Guichet, qui modifie les mêmes lignes et formulaires.

## 2. Lot 1 : streaks

Cette règle remplace l'arbitrage n°10 du plan sur le compte en semaines.

| Cas | Effet |
| --- | --- |
| Jour réussi, prévu ou non | Streak +1 |
| Jour prévu passé et non réussi | Un manqué |
| Semaine terminée sous N, habitude « N fois par semaine » | Un seul manqué pour la semaine |
| Semaine ou journée en cours | Aucune pénalité |
| Jour non prévu sans saisie | Neutre |
| Jour sauté (`SKIPPED`) ou archivé | Neutre |
| Objectif « au plus » sans saisie, jour prévu passé | Réussi |

Un manqué consomme un gel s'il en reste, sinon le streak retombe à 0. Les règles de gel ne changent pas : un gel tous les 6 jours réussis, stock maximum 2, record conservé.

**Modifications**

- `Habit.tracksStreak()` est supprimée.
- `HabitService` rejoue l'historique depuis la première saisie selon le tableau ci-dessus. Le jour « prévu » vient de `isDueOn`.
- `closeHabitDays` ferme tous les jours prévus de toutes les habitudes non archivées, et recalcule les habitudes « N fois par semaine ».
- `streakBadge` affiche toujours `N jours de suite`. Le suffixe `sem.` disparaît. `frequencyLabel` reste inchangé.

**Reprise de l'existant.** Le job nocturne recalcule une fois tous les streaks depuis l'historique après le déploiement. Certains chiffres changent : c'est attendu, et le recalcul reste idempotent.

Pour une habitude « N fois par semaine », le chiffre compte des jours réussis, pas forcément consécutifs.

## 3. Lot 4 : archivage

« Mettre en pause » disparaît. Seul reste « Archiver ».

### 3.1 Données

Migration Flyway :

```sql
CREATE TABLE habit_archive_period (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    habit_id    BIGINT NOT NULL REFERENCES habit (id) ON DELETE CASCADE,
    archived_on DATE   NOT NULL,
    restored_on DATE
);
```

- Une habitude est archivée si elle a une période sans `restored_on`.
- Chaque habitude a au plus une période ouverte, garanti par un index unique partiel.
- `is_active` est supprimée après la reprise : une habitude à `false` reçoit une période ouverte commençant à la date de migration. Les pauses passées ne sont pas connues et ne sont donc pas rattrapées.

Les jours de `archived_on` inclus à `restored_on` exclu sont neutres. Aucune ligne « sautée » n'est écrite : elle laisserait de fausses marques sur la heatmap.

### 3.2 API GraphQL

```graphql
type Habit { archived: Boolean! }   # remplace isActive

extend type Query {
    habits(archived: Boolean = false): [Habit!]!
    archivedHabitByName(name: String!): Habit
}

extend type Mutation {
    archiveHabit(id: ID!): Habit!
    restoreHabit(id: ID!): Habit!
}
```

- `UpdateHabitInput.isActive` est retiré.
- `archivedHabitByName` compare sans tenir compte de la casse ni des espaces en trop, et renvoie la plus récemment archivée.
- Une habitude archivée n'apparaît ni dans la liste, ni dans Ma journée, ni dans le score, et le job nocturne l'ignore. Son historique, son record et ses gels sont conservés.

### 3.3 Écrans

- Détail d'une habitude : bouton « Archiver ».
- Bas de l'écran Habitudes : lien discret `Archivées (3)`, masqué s'il n'y en a aucune.
- Nouvelle route `/habit/archived` : liste avec un bouton « Ressortir » par habitude.
- Création d'une habitude : avant d'enregistrer, le formulaire appelle `archivedHabitByName`. Sur une correspondance, il demande `Une habitude archivée s'appelle « Lire ». La ressortir ?`.
  - Oui : `restoreHabit`, ce qui venait d'être saisi n'est pas appliqué.
  - Non : une nouvelle habitude est créée, l'archivée reste de côté.
- La modification d'une habitude existante ne déclenche pas cette question.

## 4. Lot 2 : tags

Les habitudes n'ont pas de tags.

### 4.1 Titre avec tags

`TaskTitleParser`, classe pure, s'applique uniquement à la création d'une tâche.

| Saisie | Titre | Tags |
| --- | --- | --- |
| `Courir #sport #santé` | `Courir` | `sport`, `santé` |
| `Réviser le C#` | `Réviser le C#` | aucun |
| `#urgent Payer le loyer` | `Payer le loyer` | `urgent` |
| `#sport #Sport Courir` | `Courir` | `sport` |
| `#sport` | refusé | `Cette tâche n'a pas de titre` |

- Un tag commence par `#` en début de mot, et contient des lettres (accents compris), des chiffres, `-` ou `_`.
- La comparaison avec les tags existants ignore la casse : `#Sport` réutilise `sport`, et un tag nouveau garde l'écriture saisie.
- Un tag inconnu est créé dans la même transaction, avec une couleur de la palette, tirée côté serveur.

La palette, aujourd'hui dans `lists.tsx`, devient une constante backend pour ces créations.

### 4.2 Formulaires

- `UpdateTaskInput` gagne `tagIds`. Absent, il laisse les tags inchangés.
- Création et détail de tâche : sélection multiple de tags existants.
- `tagIds` et les tags du titre s'additionnent à la création.
- La saisie rapide de Ma journée passe par `createTask` et bénéficie donc du parseur.

## 5. Lot 3 : suppressions

La création de catégories et de tags existe déjà dans l'écran Listes.

Migration Flyway :

- `task.category_id` et `habit.category_id` passent en `ON DELETE SET NULL`.
- La table `habit_tag`, inutilisée, est supprimée.

API GraphQL :

```graphql
type Category { usageCount: Int! }   # tâches et habitudes, archivées comprises
type Tag      { usageCount: Int! }   # tâches

extend type Mutation {
    deleteCategory(id: ID!): Boolean!
    deleteTag(id: ID!): Boolean!
}
```

Le comptage s'appuie sur un `@BatchMapping` ou une requête groupée, pour éviter une requête par ligne.

Écran Listes : un bouton « Supprimer » par catégorie et par tag, avec confirmation :

- Sans usage : `Supprimer « Sport » ?`.
- Catégorie utilisée : `12 éléments garderont leur contenu, sans catégorie.`
- Tag utilisé : `Ce tag sera retiré de 12 tâches.`

`lib/confirm.ts` expose `confirmAction`, car `Alert` de React Native n'a pas d'effet sur le web : `window.confirm` sur web, `Alert.alert` sur natif. Le lot 4 l'utilise aussi.

Les scores déjà clos ne changent pas.

## 6. Lot 5 : raccourci

- Hook `useNewTaskShortcut`, branché dans `AdaptiveShell`, donc actif uniquement une fois connecté.
- Web uniquement : aucun effet sur natif, y compris avec un clavier physique.
- `Shift+A` ouvre `/task/new`.
- Ignoré si le focus est dans un `input`, un `textarea` ou un élément `contenteditable`, ou si `Ctrl`, `Alt` ou `Meta` est enfoncé, ou si l'événement est une répétition de touche.
- La décision est une fonction pure, testable sans DOM.

## 7. Erreurs

| Situation | Comportement |
| --- | --- |
| Titre sans texte hors tags | Erreur de validation, message de la section 4.1 |
| Suppression d'une catégorie ou d'un tag d'un autre utilisateur | `NotFoundException`, comme les autres domaines |
| `archiveHabit` sur une habitude déjà archivée, `restoreHabit` sur une habitude active | Sans effet, renvoie l'habitude |
| Échec de `archivedHabitByName` | Message d'erreur du formulaire, l'habitude n'est pas créée |
| Confirmation refusée | Aucune requête |

## 8. Tests

**Backend, écrits avant le code**

- Streaks par séquences de jours : jours prévus manqués et neutres, jour fait hors prévu, semaine sous N avec un seul manqué, semaine en cours sans pénalité, gel, record.
- `TaskTitleParser` : tous les exemples de la section 4.1.
- Archivage : jours neutres à la reprise avec streak et gels intacts, périodes multiples, index unique, nom insensible à la casse, plus récente en premier.
- Reprise de migration : habitude en pause devenue archivée.
- `@GraphQlTest` pour chaque query et mutation ajoutée, avec cas nominal et cas d'erreur.
- Job nocturne : idempotence conservée avec toutes les fréquences.

**Mobile**

- `confirmAction`, décision du raccourci, libellés de streak.
- `npx tsc --noEmit`, `npx expo lint`, tests, comme en CI.

**À la main, sur le web**

Tous les parcours : `#tag` en saisie rapide, sélection de tags, suppression avec confirmation, archivage, reprise par le nom, lien `Archivées`, `Shift+A` hors et dans un champ.

**Prérequis** : Node pour la partie mobile (`nvm install lts`, puis `nvm use lts`).

## 9. Documents à mettre à jour

- Cahier des charges : sections 3, 4, 8 et 13, écarts levés.
- Plan de développement : arbitrage n°10, avec un nouvel arbitrage daté.
- Spec Guichet : retirer les mentions de semaines et de `sem.` dans le streak, et tenir compte du bouton « Archiver ».
- `TODO.md` : nouvelle phase, avec les tâches issues du plan d'implémentation.

## 10. Hors périmètre

- Tags sur les habitudes.
- Lecture de `#tag` à la modification d'un titre.
- Renommage de catégorie ou de tag.
- Suppression définitive d'une habitude.
- Raccourcis clavier autres que `Shift+A`.
