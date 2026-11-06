# Identité « Guichet » : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Appliquer l'identité Guichet à toute l'app Expo : tokens, polices, tampon animé, heatmap à disques, navigation, icône et splash.

**Architecture:** La logique du tampon est pure dans `lib/stamp.ts`. `Stamp` dessine, `StampSlot` anime. Le reste passe par les tokens de `theme.ts` et les composants de `ui.tsx`, sans changer de route ni de requête.

**Tech Stack:** Expo 57, React Native 0.86, `react-native-svg`, Reanimated, `expo-haptics`, `@expo-google-fonts`, Jest.

**Spec:** `docs/superpowers/specs/2026-11-06-identite-guichet-design.md`

## Global Constraints

- À réaliser après `docs/superpowers/plans/2026-11-06-streaks-tags-archivage.md`, dont dépendent les lignes et le streak en jours.
- Node installé (`nvm install lts`, puis `nvm use lts`), `npm ci` dans `mobile/`.
- Vérification de chaque tâche : `npx tsc --noEmit`, `npx expo lint`, `npm test`, depuis `mobile/`.
- Dépendances ajoutées uniquement avec `npx expo install`.
- La heatmap reste une grille de `View`, sans SVG.
- Aucune requête GraphQL, route ou règle métier ne change.
- `flame`, `heat` et `success` ne doivent subsister nulle part.
- Commits en français, au format `domaine : description`.

## Review Focus

- **Refetch pendant l'affichage :** le rafraîchissement d'une minute de Ma journée ne rejoue aucune animation. Test dans la tâche 3.
- **Annulation rapide :** cocher puis décocher en moins de 200 ms laisse l'écran sans cachet. Test dans la tâche 3.
- **Échec de chargement des polices :** l'app s'ouvre quand même. Test dans la tâche 1.
- **Valeurs décimales ou très longues :** `2.5` s'écrit `2,5 L`, et `1234567 pas` tient dans le cachet. Tests dans la tâche 2.
- **Habitude « au plus » sans saisie :** jamais de cachet. Test dans la tâche 2.

---

### Task 1: Tokens et polices

**Files:**
- Create: `mobile/src/constants/theme.test.ts`
- Modify: `mobile/src/constants/theme.ts`, `mobile/src/components/ui.tsx`, `mobile/src/app/_layout.tsx`, `mobile/src/global.css`, `mobile/package.json`
- Modify tous les usages de `flame`, `heat`, `success` : `checkable-row.tsx`, `value-row.tsx`, `year-heatmap.tsx`, `habits.tsx`

**Interfaces:**
- Produces: `Colors.light/dark` selon la section 3.1 de la spec, avec `slot` ; `Fonts = { titleSemi, title, body, bodyBold }` ; `contrastRatio(foreground: string, background: string): number` ; `shouldHoldSplash(status: string, fontsLoaded: boolean, fontError: Error | null): boolean`.

- [ ] **Step 1: Écrire `theme.test.ts`**

```ts
describe.each(['light', 'dark'] as const)('%s', (mode) => {
  it.each(['text', 'textSecondary', 'accent', 'danger'] as const)('%s atteint 4,5:1 sur le papier', (token) => {
    expect(contrastRatio(Colors[mode][token], Colors[mode].background)).toBeGreaterThanOrEqual(4.5);
  });
  it('ne garde aucun ancien token', () => {
    expect(Colors[mode]).not.toHaveProperty('flame');
    expect(Colors[mode]).not.toHaveProperty('heat');
    expect(Colors[mode]).not.toHaveProperty('success');
  });
});
expect(shouldHoldSplash('signedIn', false, null)).toBe(true);
expect(shouldHoldSplash('signedIn', false, new Error('réseau'))).toBe(false);
expect(shouldHoldSplash('signedIn', true, null)).toBe(false);
expect(shouldHoldSplash('loading', true, null)).toBe(true);
```

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- theme`
Expected: FAIL.

- [ ] **Step 3: Implémenter**

- Installer `@expo-google-fonts/barlow-condensed` et `@expo-google-fonts/public-sans` avec `npx expo install`.
- Tokens exacts de la section 3.1 de la spec. Les usages de `success` et `flame` passent à `accent`.
- `Label` : variantes de la section 3.2, avec la famille par variante et sans `fontWeight`. `Input` applique `Fonts.body`.
- Arrondi de 6 px sur `button`, `input` et `chip`.
- `_layout.tsx` : `useFonts`, et `shouldHoldSplash` décide du masquage et du `return null`.
- `year-heatmap.tsx` reçoit temporairement `theme.accent` avec une opacité par palier, remplacée à la tâche 5.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile
git commit -m "mobile : tokens et polices de l'identité Guichet"
```

### Task 2: Logique du tampon et cachet

**Files:**
- Create: `mobile/src/lib/stamp.ts`, `mobile/src/lib/stamp.test.ts`, `mobile/src/components/stamp.tsx`, `mobile/scripts/generate_grain.py`, `mobile/assets/images/grain-light.png`, `mobile/assets/images/grain-dark.png`
- Modify: `mobile/package.json`

**Interfaces:**
- Produces:

```ts
export function stampSeed(key: string, date?: string): number;
export function stampPose(seed: number): { rotation: number; dx: number; dy: number };
export function roughCirclePath(seed: number, radius: number): string;   // base 100, centre 50,50
export function stampDateText(iso: string): { weekday: string; day: string; month: string };
export function fitValue(value: number, unit?: string | null): { text: string; fontSize: 38 | 30 | 24 | 20 };
export function isHabitStamped(entry?: { status: HabitEntryStatus } | null): boolean;
export function Stamp(props: { seed: number; size?: 80 | 112; date?: string; value?: { text: string; fontSize: number } }): JSX.Element;
```

`Stamp` sans `date` affiche `FAIT`.

- [ ] **Step 1: Écrire `stamp.test.ts`**

```ts
expect(stampSeed('task-1', '2026-11-06')).toBe(stampSeed('task-1', '2026-11-06'));
expect(stampSeed('task-1', '2026-11-06')).not.toBe(stampSeed('task-2', '2026-11-06'));
expect(stampPose(seed)).toEqual(stampPose(seed));
// Sur 1000 graines : |rotation| <= 13, |dx| <= 2, |dy| <= 2.
expect(stampPose(stampSeed('task-1'))).not.toEqual(stampPose(stampSeed('task-2')));
expect(roughCirclePath(1, 46)).toBe(roughCirclePath(1, 46));
expect(roughCirclePath(1, 46)).not.toBe(roughCirclePath(2, 46));
expect(stampDateText('2026-11-06')).toEqual({ weekday: 'VENDREDI', day: '6', month: 'NOV 26' });
expect(stampDateText('2026-02-01').month).toBe('FÉV 26');
expect(stampDateText('2026-08-31').month).toBe('AOÛT 26');
expect(stampDateText('2026-12-31').month).toBe('DÉC 26');
expect(fitValue(2.5, 'L').text).toBe('2,5 L');
expect(fitValue(2.5, 'L').fontSize).toBe(30);
expect(fitValue(20, 'pages').fontSize).toBe(24);
expect(fitValue(10000, 'pas')).toEqual({ text: '10 000', fontSize: 20 });
expect(fitValue(1234567, 'pas').text).toBe('1 234 567');
expect(fitValue(0).text).toBe('0');
expect(isHabitStamped(undefined)).toBe(false);
expect(isHabitStamped({ status: 'MISSED' })).toBe(false);
expect(isHabitStamped({ status: 'FROZEN' })).toBe(false);
expect(isHabitStamped({ status: 'DONE' })).toBe(true);
```

Paliers de `fitValue` sur le texte `valeur unité` : 5 caractères ou moins, 30 ; 7 ou moins, 24 ; au-delà, unité retirée et 20. Le séparateur de milliers est une espace insécable fine `\u202F`, et les attendus du test l'utilisent.

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- stamp`
Expected: FAIL.

- [ ] **Step 3: Implémenter `lib/stamp.ts`**

`stampSeed` est un hachage FNV-1a sur `key|date`. Les autres valeurs dérivent d'un générateur pseudo-aléatoire amorcé, sans `Math.random`. `roughCirclePath` déforme le rayon de ±1 sur 48 points. `stampDateText` lit la date avec `parseIsoDate` et des tables françaises fixes : `DIMANCHE LUNDI MARDI MERCREDI JEUDI VENDREDI SAMEDI` et `JAN FÉV MARS AVR MAI JUIN JUIL AOÛT SEPT OCT NOV DÉC`.

- [ ] **Step 4: Créer les grains**

`generate_grain.py`, en bibliothèque standard (`zlib`, `struct`, `random` avec graine fixe), écrit deux PNG RGBA de 256×256 : points de 1 à 2 px sur 12 % de la surface, couleur `#E3E8E4` ou `#171A26`, reste transparent.

Run: `python -I mobile/scripts/generate_grain.py`
Expected: les deux fichiers existent.

- [ ] **Step 5: Implémenter `components/stamp.tsx`**

Installer `react-native-svg` avec `npx expo install`. `React.memo`. Deux anneaux tracés par `roughCirclePath` (rayons 46 et 29, épaisseurs 3,5 et 1,8), `TextPath` sur l'arc `M 15 50 A 35 35 0 0 1 85 50`, chiffre 38 à `y=60`, mois 10,5 à `y=72`, famille `Fonts.title`. Grain par `Image` du thème en superposition, `pointerEvents="none"`, `accessibilityElementsHidden`, opacité 0,94.

- [ ] **Step 6: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 7: Commit**

```bash
git add mobile
git commit -m "mobile : logique du tampon et dessin du cachet"
```

### Task 3: Geste de tamponnage

**Files:**
- Create: `mobile/src/components/stamp-slot.tsx`, `mobile/src/components/stamp-slot.test.tsx`, `mobile/src/lib/stamp-trigger.ts`
- Modify: `mobile/src/components/checkable-row.tsx`, `mobile/src/components/value-row.tsx`

**Interfaces:**
- Consumes: `Stamp`, `stampSeed`, `stampPose`
- Produces:

```ts
export type StampTransition = 'none' | 'stamp' | 'lift';
export function stampTransition(previous: boolean, current: boolean, tapped: boolean): StampTransition;
export function StampSlot(props: { stampKey: string; stamped: boolean; tapped: boolean; date?: string; value?: { text: string; fontSize: number }; children?: ReactNode }): JSX.Element;
// CheckableRow : remplace `badge` par `stampKey: string; stampDate?: string`
// ValueRow : remplace `reached` et `badge` par `stampKey: string; stamped: boolean; stampDate: string`
```

- [ ] **Step 1: Écrire les tests**

```ts
expect(stampTransition(false, true, true)).toBe('stamp');
expect(stampTransition(true, false, true)).toBe('lift');
expect(stampTransition(false, true, false)).toBe('none');   // refetch
expect(stampTransition(true, false, false)).toBe('none');
expect(stampTransition(true, true, true)).toBe('none');
```

Dans `stamp-slot.test.tsx`, avec `react-native-reanimated/mock` et `expo-haptics` simulé : pas de vibration au montage déjà tamponné ; une seule vibration après `stamp` ; aucune après `lift` ; aucune avec `stamped` passant à vrai sans `tapped` ; cocher puis décocher immédiatement laisse le cachet absent après la fin des timers.

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- stamp-slot`
Expected: FAIL.

- [ ] **Step 3: Implémenter**

- Pose : `withSequence` de l'échelle 1,5 à 0,93 à 1, en 190 ms au total, retour haptique `ImpactFeedbackStyle.Medium` hors web.
- Retrait : fondu de 120 ms.
- `useReducedMotion` : affichage direct.
- Une nouvelle transition annule celle en cours avec `cancelAnimation`.
- Rond vide : 54 px, bordure 2 px pointillée `theme.slot`.
- `CheckableRow` : `tapped` est un `ref` posé par `onToggle`, plus de fond ni de barré, filet `theme.border`, hauteur minimale 64. Le cachet ne reçoit aucun toucher.
- `ValueRow` : champ dans le rond. Avec cachet, toucher le rond masque le cachet et rouvre le champ. Au `blur`, le cachet revient si `stamped` reste vrai.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : geste de tamponnage sur les lignes"
```

### Task 4: Écrans de tâches et d'habitudes

**Files:**
- Modify: `mobile/src/app/(app)/(tabs)/index.tsx`, `tasks.tsx`, `habits.tsx`, `mobile/src/app/(app)/task/[id].tsx`, `mobile/src/app/(app)/habit/[id].tsx`

**Interfaces:**
- Consumes: `CheckableRow`, `ValueRow`, `isHabitStamped`, `fitValue`, `streakBadge`

- [ ] **Step 1: Ma journée**

Score en `Label variant="title"` couleur `accent`, sans badge. Streak dans le sous-titre via `joined`. `stampDate={date}` partout. `stamped={isHabitStamped(entry)}` sur `ValueRow`. Rappel : `` `Rappel, ${formatDateTime(task.remindAt)}` ``, sans emoji, en remplaçant le séparateur ` · ` par une virgule dans ce libellé.

- [ ] **Step 2: Tâches et sous-tâches**

`CheckableRow` sans `stampDate` : cachet `FAIT`.

- [ ] **Step 3: Habitudes**

Dans `habits.tsx`, streak en `Label variant="heading"` couleur `accent`, avec `jours` dessous. Détail d'habitude : même `ValueRow`, cachet à la date du jour.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : écrans de tâches et d'habitudes en Guichet"
```

### Task 5: Heatmap à disques et détail du jour

**Files:**
- Create: `mobile/src/lib/heat.ts`, `mobile/src/lib/heat.test.ts`
- Modify: `mobile/src/components/year-heatmap.tsx`, `mobile/src/app/(app)/day/[date].tsx`

**Interfaces:**
- Produces: `discRatio(value: number | null): number | null`.

- [ ] **Step 1: Écrire `heat.test.ts`**

```ts
expect(discRatio(null)).toBeNull();
expect(discRatio(0)).toBe(0.36);
expect(discRatio(24)).toBe(0.36);
expect(discRatio(25)).toBe(0.55);
expect(discRatio(49)).toBe(0.55);
expect(discRatio(50)).toBe(0.75);
expect(discRatio(79)).toBe(0.75);
expect(discRatio(80)).toBe(1);
expect(discRatio(100)).toBe(1);
```

- [ ] **Step 2: Vérifier l'échec**

Run: `npm test -- heat`
Expected: FAIL.

- [ ] **Step 3: Implémenter**

Cellule transparente et touchable, `View` centrée de diamètre `cell.width * ratio`, couleur `accent`, sans disque pour `null`. `bucket` est supprimée. Détail du jour : avec un score, `Stamp` 112 à la date du jour et score à côté. Sans rien de prévu, pas de cachet, seulement `Rien de prévu ce jour-là.`.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : heatmap à disques et cachet du jour"
```

### Task 6: Navigation, connexion et focus

**Files:**
- Modify: `mobile/src/app/(app)/(tabs)/_layout.tsx`, `mobile/src/components/auth-form.tsx`, `mobile/src/components/ui.tsx`, `mobile/src/components/checkable-row.tsx`

- [ ] **Step 1: Navigation**

`TABS` perd `icon`. Libellés en `Fonts.titleSemi` 14 px. Mobile : trait de 3 px `accent` au-dessus de l'onglet actif. Large : trait à gauche, `HabitTracker` en `Label variant="heading"`.

- [ ] **Step 2: Connexion et inscription**

`Stamp` 112 à `todayIso()` au-dessus du formulaire, `seed = stampSeed('auth', date)`.

- [ ] **Step 3: Focus clavier**

`Pressable` de `Button`, `Chip` et lignes : style `({ focused })` sur le web, contour 2 px `accent`, décalage 2 px.

- [ ] **Step 4: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test`
Expected: aucun échec.

- [ ] **Step 5: Commit**

```bash
git add mobile/src
git commit -m "mobile : navigation, connexion et focus en Guichet"
```

### Task 7: Icône et splash

**Files:**
- Create: `mobile/scripts/icon.html`
- Modify: `mobile/app.json`, `mobile/assets/images/icon.png`, `favicon.png`, `splash-icon.png`, `android-icon-foreground.png`, `android-icon-background.png`, `android-icon-monochrome.png`, `mobile/assets/expo.icon/`
- Delete: images Expo restantes sans usage, après `git grep`

- [ ] **Step 1: Générer les images**

`icon.html` dessine le cachet `FAIT`, encre `#4A2BB0` sur papier `#E3E8E4`, avec paramètres d'URL `transparent`, `mono`, `size`. Rendu par Chrome sans interface :

```bash
"/c/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --hide-scrollbars --default-background-color=00000000 --window-size=1024,1024 --screenshot=mobile/assets/images/icon.png "file:///D:/Projet/habitTracker/mobile/scripts/icon.html"
```

Répéter pour chaque image, à ses dimensions d'origine, relevées avec `file`.

- [ ] **Step 2: Mettre à jour `app.json`**

Fond Android et splash `#E3E8E4`, `imageWidth` 120.

- [ ] **Step 3: Vérifier**

Run: `npx tsc --noEmit && npx expo lint && npm test && npx expo export --platform web`
Expected: aucun échec, export terminé.

- [ ] **Step 4: Commit**

```bash
git add mobile
git commit -m "mobile : icône et splash Guichet"
```

### Task 8: Vérification finale et documents

**Files:**
- Modify: `TODO.md`, `docs/Cahier des charges – Habit Tracker.md`, `mobile/README.md`

- [ ] **Step 1: Vérifier sur le web**

Run: `docker compose --env-file .env -f infra/compose.yaml -f infra/compose.dev.yaml up --build`

Sur `http://localhost:8081`, à 360 et 1280 px, en clair et en sombre : tous les écrans de la section 6 de la spec, focus au clavier, cachet sans débordement horizontal, tap sur une ligne sous un cachet voisin.

Expected: aucun écart. Tout écart repart dans la tâche concernée.

- [ ] **Step 2: Donner la liste de contrôle téléphone à l'utilisateur**

Polices dans le texte en arc, vibration à la pose et absence au retrait, fluidité sur une longue liste, icône et splash, thèmes clair et sombre.

- [ ] **Step 3: Mettre à jour les documents**

Cahier : section 14 passée en livrée, 4.3 et 6.3 avec les disques d'encre. `TODO.md` : phase « Identité Guichet » cochée. `mobile/README.md` : `lib/stamp.ts` et `scripts/`.

- [ ] **Step 4: Commit**

```bash
git add docs TODO.md mobile/README.md
git commit -m "documentation : identité Guichet livrée"
```
