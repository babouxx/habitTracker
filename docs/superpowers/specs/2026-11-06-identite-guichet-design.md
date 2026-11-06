# Identité visuelle « Guichet » de l'application mobile

Date : 2026-11-06. Statut : en attente de relecture.

Maquette de référence : [`docs/superpowers/mockups/2026-11-06-guichet-app.html`](../mockups/2026-11-06-guichet-app.html), à ouvrir dans un navigateur. En cas d'écart, cette spec fait foi.

## 1. Objectif

Donner une identité propre au client Expo (`mobile/`), aujourd'hui sans caractère : thème blanc ou quasi-noir, accent bleu, police système, heatmap verte, icône Expo par défaut.

Le cahier des charges fixe la contrainte : cocher doit prendre un tap, ne jamais être fastidieux, et les streaks doivent donner envie de revenir. L'identité sert cette contrainte en faisant de chaque coche un coup de tampon.

**Concept.** L'app est un guichet : papier de formulaire, encre violette, cachet dateur. Chaque action accomplie laisse un cachet portant le jour où elle a été faite.

**Critères de réussite**

- Toute l'app reprend les tokens et les polices, en clair et en sombre.
- Un tap sur une ligne pose le tampon, avec animation et vibration, sans attendre le serveur.
- Aucun comportement métier, route, requête ou mutation ne change.
- Les tests, le typage et le lint passent, et les vérifications manuelles de la section 8 sont faites.

## 2. Périmètre

**Inclus** : tokens de thème, polices, composants partagés, tampon, écrans listés en section 6, icône de l'app, splash, phase dédiée dans `TODO.md`.

**Exclus**

- Backend et GraphQL, dont la date de complétion des tâches.
- Nouvel écran ou nouvelle route.
- Réglage manuel du thème : le mode sombre suit le système.
- Son au tamponnage.

## 3. Fondations

### 3.1 Tokens (`constants/theme.ts`)

Les noms existants sont conservés pour limiter les changements dans les écrans.

| Token | Clair | Sombre | Rôle |
| --- | --- | --- | --- |
| `background` | `#E3E8E4` | `#171A26` | Papier |
| `text` | `#1D2230` | `#E6E8EC` | Texte principal |
| `textSecondary` | `#535A66` | `#A6ADBB` | Texte secondaire |
| `accent` | `#4A2BB0` | `#B7A6FF` | Encre |
| `onAccent` | `#FFFFFF` | `#171A26` | Texte sur encre |
| `border` | `#B9C2BE` | `#333848` | Filet de formulaire |
| `backgroundElement` | `#F2F5F2` | `#22263A` | Champs, barre latérale |
| `backgroundSelected` | `#D9D3F0` | `#2E2A52` | Sélection |
| `danger` | `#A8231B` | `#FF9A8B` | Retards, erreurs |
| `slot` (nouveau) | `#A5AEAC` | `#4A5064` | Rond pointillé vide |

`flame`, `heat` et `success` sont supprimés. Leurs usages passent à `accent`. Le fichier ne conserve aucun alias vers ces anciens noms.

### 3.2 Typographie

- Titres et chiffres : Barlow Condensed (600, 700).
- Texte : Public Sans (400, 700).
- Paquets : `@expo-google-fonts/barlow-condensed` et `@expo-google-fonts/public-sans`.
- `fontWeight` ne sélectionne pas la graisse d'une police chargée sur natif : `constants/theme.ts` expose une famille par graisse, et les variantes de `Label` la portent.
- `Input` applique Public Sans.
- `app/_layout.tsx` attend `useFonts` avant de masquer le splash.

| Variante | Police | Taille / interligne |
| --- | --- | --- |
| `title` | Barlow Condensed 700 | 34 / 38 |
| `heading` | Barlow Condensed 600 | 22 / 26 |
| `body` | Public Sans 400 | 16 / 22 |
| `small` | Public Sans 400 | 13 / 18 |

### 3.3 Formes

- `CheckableRow` et `ValueRow` perdent fond et arrondi : ce sont des lignes de formulaire séparées par un filet `border` de 1 px, hauteur minimale 64 px.
- Boutons, champs et chips ont un arrondi de 6 px.

### 3.4 Icône et splash

- Icône : cachet violet sur papier, décliné pour iOS (`assets/expo.icon`), Android (icône adaptative et monochrome) et le favicon web. Le cachet de l'icône porte « FAIT », sans date.
- Splash : fond `#E3E8E4`, cachet centré.
- `app.json` est mis à jour en conséquence, et les images Expo devenues inutiles sont retirées.

## 4. Tampon

### 4.1 Dépendance

`react-native-svg`, installé avec `npx expo install`. La heatmap reste une grille de `View`, conformément au plan (§9) : le tampon ne concerne qu'une vingtaine d'éléments à l'écran.

Skia a été écarté pour son poids sur le web, et les `View` seules parce qu'elles ne permettent pas de tracé irrégulier.

### 4.2 Découpage

| Fichier | Responsabilité | Dépend de |
| --- | --- | --- |
| `lib/stamp.ts` | Fonctions pures : pose, tracé irrégulier, texte du cachet, raccourcissement de valeur, décision de tamponner | Rien de React |
| `components/stamp.tsx` | Dessin SVG d'un cachet à partir de ses props, mémoïsé | `react-native-svg`, `useTheme` |
| `components/stamp-slot.tsx` | Rond pointillé, animation, vibration | `Stamp`, Reanimated, `expo-haptics` |

### 4.3 Cachet

- Double anneau (rayons 46 et 29 sur une base de 100).
- Avec date : jour de la semaine en arc via `textPath`, numéro du jour au centre, mois et année sur deux chiffres dessous (`VENDREDI`, `6`, `NOV 26`).
- Avec valeur : la valeur remplace le numéro du jour.
- Sans date : `FAIT` au centre, sans texte en arc.
- Diamètres : 80 px dans une ligne, 112 px sur le détail d'un jour et sur la connexion.

La pose et le tracé dérivent d'une graine calculée à partir de l'identifiant de la ligne et de la date : inclinaison dans ±13°, décalage dans ±2 px, anneaux légèrement déformés. Un même tampon reste identique d'un affichage à l'autre.

Le grain vient de deux PNG transparents, un par thème, dont les points ont la couleur du papier. Posés sur le cachet, ils sont invisibles hors de l'encre.

Les noms de jours et de mois viennent d'une table française fixe, en majuscules et accentuée : `JAN FÉV MARS AVR MAI JUIN JUIL AOÛT SEPT OCT NOV DÉC`.

### 4.4 Date portée par le cachet

La date doit être vraie.

| Lieu | Contenu du cachet |
| --- | --- |
| Ma journée, habitude binaire ou tâche | Date du jour affiché |
| Ma journée, habitude chiffrée | Date du jour affiché, valeur au centre |
| Écran Tâches, sous-tâches | `FAIT`, car l'app ne connaît pas la date de complétion |
| Détail d'un jour | Date du jour consulté |
| Connexion, inscription | Date du jour |

### 4.5 Quand tamponner

- Tâche, sous-tâche ou habitude binaire : quand l'élément est fait.
- Habitude chiffrée : uniquement si une saisie existe avec le statut `DONE`. Une habitude `AT_MOST` sans saisie n'est jamais tamponnée, même si `reached` vaut vrai dans le code actuel.

### 4.6 Valeurs longues

Selon la longueur du texte à afficher : taille normale, puis deux paliers plus petits, puis retrait de l'unité. `2,5 L` tient tel quel, `10 000 pas` devient `10 000`. La valeur complète reste dans le champ et dans le libellé d'accessibilité.

### 4.7 Geste

- Toute la ligne reste la cible du tap, et les rôles `checkbox` existants sont conservés. Le cachet est masqué aux lecteurs d'écran.
- Pose : échelle 1,5 → 0,93 → 1 en 190 ms maximum, avec un retour haptique moyen, sur natif uniquement.
- Retrait : fondu, sans vibration.
- L'animation ne se déclenche qu'après un tap, jamais au montage ni lors d'un refetch.
- Avec `useReducedMotion`, le cachet apparaît sans mouvement.
- Le cachet ne capte aucun toucher (`pointerEvents="none"`) : débordant sur une ligne voisine, il ne bloque pas le tap sur celle-ci.
- La coche optimiste de `use-check-actions` n'est pas modifiée.

## 5. Composants partagés

- `Label`, `Input`, `Button`, `Chip`, `Field` : tokens et polices de la section 3.
- `lib/labels.ts` : `streakBadge` renvoie `12 jours de suite` ou `4 semaines de suite`, sans emoji.
- `YearHeatmap` : cellule transparente contenant un disque `accent` de 36, 55, 75 ou 100 % de sa taille, selon les seuils actuels (25, 50, 80). Un jour sans donnée n'a pas de disque mais reste touchable.
- Sur web, lignes et boutons affichent un contour de focus à l'encre au clavier.

## 6. Écrans

| Écran | Changements |
| --- | --- |
| Ma journée | Score en chiffre Barlow à l'encre, sans badge. Streak dans le sous-titre. Titres non barrés. Rappels sans emoji : `Rappel, ven. 6 nov. à 14:30`. |
| Tâches, détail de tâche | Lignes de formulaire, cachet `FAIT`. |
| Habitudes | Streak en chiffre Barlow à l'encre, avec `jours` ou `sem.` dessous. |
| Stats, détail d'habitude | Heatmap à disques. |
| Détail d'un jour | Cachet de 112 px et score en tête. Sans rien de prévu : pas de cachet, seulement `Rien de prévu ce jour-là`. |
| Navigation | Libellés Barlow Condensed sans icônes. Mobile : trait d'encre de 3 px au-dessus de l'onglet actif. Large : trait à gauche, `HabitTracker` en tête. |
| Connexion, inscription | Cachet de 112 px à la date du jour au-dessus du formulaire. |
| Listes, Réglages, formulaires | Héritent de `ui.tsx`, sans traitement propre. |

**Habitude chiffrée.** La saisie se fait dans le rond. Une fois le cachet posé, toucher le rond rouvre le champ. À la sortie du champ, le cachet revient si la saisie reste `DONE`.

## 7. Erreurs

| Situation | Comportement |
| --- | --- |
| Échec de chargement d'une police | L'app s'ouvre avec la police système. Le splash ne bloque jamais. |
| Échec d'une coche côté serveur | Retour en arrière optimiste existant, le cachet disparaît en fondu. |
| Valeur invalide | Pas de cachet, comportement actuel de `parseNumber`. |

## 8. Vérification

**Prérequis.** Node doit être installé (`nvm install lts`, puis `nvm use lts`), ainsi que les dépendances de `mobile/`. Aucune de ces étapes n'est faite à la date de cette spec.

**Tests Jest**

- `lib/stamp.test.ts` : stabilité de la pose, bornes, texte de date avec accents, raccourcissement des valeurs, règle `AT_MOST`.
- Libellés de streak.
- Taille des disques de la heatmap selon les seuils.
- Contraste : `text`, `textSecondary`, `accent` et `danger` sur `background` atteignent 4,5:1 dans les deux thèmes.

**Commandes** : `npx tsc --noEmit`, `npx expo lint` et les tests, comme en CI.

**Web, à la main** : tous les écrans de la section 6 à 360 et 1280 px, en clair et en sombre, avec le backend Docker. Vérifier le focus au clavier.

**Téléphone, à la main, par l'utilisateur** : polices dans le texte en arc, vibration, fluidité sur une longue liste, icône et splash.

## 9. Suivi

Une nouvelle phase « Identité Guichet » est ajoutée à `TODO.md`, avec les tâches issues du plan d'implémentation.
