# Cahier des charges – Habit Tracker

2026-09-18 · @Someone

## 1. Contexte et objectifs

Ce document a pour but de cadrer les besoins fonctionnels et techniques d'une application personnelle de type **habit tracker / gestion de productivité**, avant le développement.

**Objectif principal :** disposer d'un outil unique, auto-hébergé, qui combine :

- la gestion de tâches (TODO, y compris récurrentes) ;
- le suivi d'habitudes dans le temps ;
- la génération automatique d'un emploi du temps basé sur des objectifs définis par l'utilisateur.

**Contexte technique connu :** stack cible Spring Boot + PostgreSQL (backend), React Native/Expo (mobile), déploiement via Docker Compose, en monorepo (backend, mobile, infra).

> **Principe directeur (contrainte UX majeure) :** l'application doit rester la plus simple et rapide possible à utiliser au quotidien — remplir ses métriques ne doit jamais être perçu comme fastidieux. Streaks, badges et récompenses doivent rendre l'usage addictif (au sens positif) : le but est de maximiser le taux de complétion des objectifs et d'éviter le décrochage de l'utilisateur.

> **Objectif pédagogique (point important) :** au-delà de la création de l'application elle-même, ce projet vise avant tout à **apprendre** (infrastructure, code, nouvelles technologies). Les choix techniques doivent donc rester le plus pédagogiques possible, y compris quand ils ne sont pas les plus simples ou les plus rapides à mettre en œuvre.

## 2. Vision produit et cas d'usage

L'application doit répondre à un besoin quotidien simple : **"qu'est-ce que je dois faire aujourd'hui, et est-ce que je tiens mes objectifs sur la durée ?"**

Exemple de scénario d'usage type :

1. L'utilisateur définit un objectif (« faire du sport 3x/semaine », « lire 20 min/jour », « réviser le projet X »).
2. L'application propose automatiquement des créneaux dans l'emploi du temps pour atteindre cet objectif.
3. Chaque jour, l'utilisateur consulte sa TODO du jour (tâches ponctuelles + occurrences des tâches récurrentes + créneaux planifiés).
4. Il coche ce qu'il a fait ; l'app calcule un score et met à jour les statistiques/heatmap.
5. En cas d'échec répété sur une habitude, l'app peut proposer un ajustement (créneau différent, fréquence réduite, rappel supplémentaire).

**Utilisateurs cibles :** usage strictement personnel dans un premier temps (mono-utilisateur), avec une architecture qui n'exclut pas un futur multi-utilisateur.

**Compatibilité multi-appareils :** l'application doit être utilisable sur **ordinateur, tablette et mobile**, pas uniquement sur mobile.

## 3. Fonctionnalités – Tâches TODO et récurrence

### 3.1 Tâches simples (ponctuelles)

- Titre, description, date/heure d'échéance optionnelle, priorité (basse/moyenne/haute), tags/catégories, statut (à faire / en cours / fait / abandonné).
- Sous-tâches (checklist imbriquée).
- Pièces jointes / notes libres.
- Estimation de durée (pour aider au placement dans l'emploi du temps, cf. section 5).

### 3.2 Tâches récurrentes

- Règles de récurrence : quotidienne, hebdomadaire (jours précis, ex. lun/mer/ven), mensuelle (date fixe ou « n-ième jour de la semaine »), personnalisée (tous les X jours), basée sur un compteur (ex. « tous les 3 jours après la dernière fois »).
- Génération automatique des occurrences futures (fenêtre glissante, ex. J+30) sans dupliquer physiquement chaque instance en base tant que non nécessaire.
- Possibilité de modifier/supprimer **une seule occurrence** sans casser la règle générale (comme Google Calendar).
- Historique conservé même après modification de la règle (pour ne pas fausser les stats passées).
- Fin de récurrence : date de fin, nombre d'occurrences, ou infini.
- Rattrapage : que faire si une occurrence récurrente n'est pas faite (report auto ? marquage "manqué" ? pénalité de score ?).

### 3.3 Organisation

- Listes/projets pour regrouper les tâches.
- Vue "Aujourd'hui", "À venir", "En retard", "Toutes".
- Filtres et tri (par priorité, tag, échéance).
- Tâches liées à un objectif (lien vers section 5) vs tâches indépendantes.

**Écran principal :** la vue par défaut de l'application est « **Ma journée** », regroupant toutes les tâches et habitudes du jour. Le remplissage (cocher une occurrence) doit être aussi rapide et fluide que possible (idéalement 1 tap).

## 4. Fonctionnalités – Suivi des habitudes (tracking)

Une « habitude » est une variante de tâche récurrente centrée sur la régularité plus que sur l'échéance unitaire.

### 4.1 Définition d'une habitude

- Nom, catégorie (santé, sport, apprentissage, travail, bien-être…), fréquence cible (ex. 3x/semaine, tous les jours).
- Type de suivi : binaire (fait/pas fait), quantitatif (ex. nombre de pages lues, minutes de sport, verres d'eau), ou échelle (ex. humeur 1-5).
- Objectif chiffré optionnel (ex. 10 000 pas/jour, 30 min de lecture).

### 4.2 Suivi et historique

- Enregistrement quotidien rapide (un tap pour marquer fait).
- Historique complet consultable par habitude.
- **Streaks** (séries de jours consécutifs) : streak actuel + meilleur streak.
- Taux de réussite sur une période (7j / 30j / 90j / année).
- Notes/journal optionnel associé à chaque entrée (« pourquoi ça n'a pas été fait »).

### 4.3 Visualisation

- Heatmap type "GitHub contributions" par habitude et globale (cf. section 6).
- Graphiques de tendance (évolution du taux de complétion dans le temps).
- Vue calendrier avec code couleur par niveau de complétion.

### 4.4 Motivation

- Rappels/notifications configurables par habitude.
- Badges/récompenses pour les paliers de streaks (7j, 30j, 100j…).
- Comparaison période actuelle vs période précédente.

### 4.5 Catégories et objectifs multi-métriques

- Catégories suggérées par défaut : travail/scolaire, sport, diète/alimentation, écrans, autres (personnalisables par l'utilisateur).
- Un objectif peut suivre **plusieurs métriques à la fois** plutôt qu'une seule (ex. courir 5 km, boire moins de X cafés/semaine, limiter le temps d'écran quotidien).

### 4.6 Système de "gel" de streak (freeze)

- Tous les **6 jours de streak**, l'utilisateur gagne un **gel** (stock maximum : 2).
- Si un jour l'objectif n'est pas rempli, un gel est automatiquement consommé pour **préserver la streak** au lieu de la casser.
- Le **meilleur streak** (record) reste conservé en mémoire même après la fin d'une série en cours.

## 5. Fonctionnalités – Génération intelligente de l'emploi du temps

C'est la fonctionnalité différenciante : transformer des **objectifs** en **créneaux concrets** dans un planning.

### 5.1 Définition d'un objectif

- Objectif = association d'une tâche/habitude + une fréquence + une durée estimée + des contraintes (ex. « seulement le matin », « pas le week-end », « minimum 2h entre deux sessions »).
- Priorité relative entre objectifs (pour arbitrer en cas de conflit de créneaux).
- Plage de disponibilité globale de l'utilisateur (heures de travail bloquées, heures de sommeil, créneaux fixes déjà pris).

### 5.2 Algorithme de génération

- Import/déclaration des créneaux déjà occupés (manuel, ou plus tard synchronisation avec un calendrier externe type Google Calendar/CalDAV).
- Moteur de placement automatique qui remplit les créneaux libres selon : priorité, durée estimée, fréquence cible, contraintes horaires, équilibrage (éviter de tout mettre le même jour).
- Génération à la semaine (ou au jour) avec régénération possible à la demande.
- Gestion des conflits : si tout ne rentre pas, proposer une priorisation ou signaler les objectifs non satisfaits.

### 5.3 Interaction utilisateur avec le planning généré

- Le planning généré reste **modifiable manuellement** (drag & drop, déplacer/étendre/réduire un créneau).
- Verrouillage d'un créneau pour qu'il ne soit pas déplacé lors d'une régénération.
- Statut réel vs planifié : marquer un créneau comme fait / non fait / reporté.
- Réajustement automatique : si un créneau est manqué, proposer un nouveau créneau (replanification) plutôt que de simplement l'abandonner.

### 5.4 Niveaux de sophistication (à prioriser, voir section 11)

- **V1 simple :** placement glouton (premier créneau libre qui convient), sans réel optimisateur.
- **V2 :** score de qualité de placement (préférences horaires respectées, équilibrage des jours).
- **V3 (option avancée) :** apprentissage des habitudes réelles de l'utilisateur (heures où les tâches sont le plus souvent réellement accomplies) pour affiner les suggestions futures.

### 5.5 Indisponibilités et préférences horaires

- L'utilisateur peut renseigner des **moments d'indisponibilité** (cours, travail, etc.) ; l'algorithme de génération **doit obligatoirement s'y adapter** (contrainte dure, jamais de placement dessus).
- Pour chaque tâche/objectif, l'utilisateur peut préciser soit une **heure précise**, soit un **moment de la journée** (matin/midi/soir) — dans ce second cas, l'application choisit elle-même l'heure exacte dans la plage correspondante.

## 6. Fonctionnalités – Scoring et visualisation (heatmap)

### 6.1 Scoring journalier

- Score du jour = fonction des tâches/habitudes complétées, pondérées par priorité/difficulté.
- Pondération configurable (une habitude "santé" peut valoir plus qu'une tâche mineure).
- Malus optionnel pour tâche en retard/manquée.
- Score normalisé (ex. sur 100) pour être comparable jour après jour.

### 6.2 Agrégations

- Score hebdomadaire / mensuel / annuel (moyenne ou somme selon la métrique).
- Comparaison par catégorie (ex. "score sport" vs "score travail").
- Tendance (progression/régression sur N semaines).

### 6.3 Heatmap

- Heatmap annuelle façon GitHub (un carré par jour, intensité de couleur = score du jour).
- Heatmap par habitude individuelle.
- Cliquer sur un jour → détail des tâches/habitudes du jour.

### 6.4 Autres visualisations possibles

- Graphique en courbe de l'évolution du score dans le temps.
- Répartition par catégorie (camembert/barres) du temps ou des tâches.
- Vue "records" (meilleur streak, meilleure semaine, etc.).

## 7. Idées complémentaires (backlog d'idées)

À trier/prioriser plus tard, mais listées pour ne rien perdre :

- **Pomodoro intégré** : lancer un minuteur directement depuis une tâche planifiée, avec suivi du temps réel passé vs estimé.
- **Mode focus** : masquer tout sauf la tâche en cours.
- **Journal/notes quotidiennes** liées à la journée (humeur, énergie, commentaire libre) corrélées avec le score.
- **Widgets** (Android/iOS) pour voir la TODO du jour et cocher sans ouvrir l'app.
- **Notifications intelligentes** : rappel plus insistant si une habitude est sur le point de casser un streak.
- **Statistiques de productivité horaire** : à quelles heures les tâches sont le plus souvent complétées (utile aussi pour l'algorithme de placement, section 5.4).
- **Objectifs à long terme / projets** : décomposition d'un objectif annuel en jalons, puis en tâches récurrentes.
- **Export/import** des données (CSV/JSON) pour sauvegarde ou analyse externe.
- **API REST documentée** (OpenAPI/Swagger) pour scripts personnels ou intégrations futures (Home Assistant, etc.).
- **Mode hors-ligne** sur mobile avec synchronisation différée.
- **Thèmes / dark mode**, personnalisation des couleurs de la heatmap.
- **Système de tags transverses** (tâches, habitudes et objectifs partagent les mêmes tags pour des vues croisées).
- **Rétrospective automatique** (résumé hebdo/mensuel généré : points forts, points à améliorer).
- **Multi-appareils** avec synchronisation temps réel (websocket ou polling).
- **Sauvegarde automatique** de la base PostgreSQL (cron + volume Docker dédié).
- **Authentification** simple (JWT) même en mono-utilisateur, pour sécuriser l'accès si exposé sur Internet.
- **Intégration calendrier externe** (lecture seule au début) pour éviter les conflits avec des événements existants.
- **Assistant IA optionnel** : suggestions de réorganisation du planning ou d'ajustement des objectifs en fonction des taux de réussite constatés.

**Idées complémentaires retenues après échange :**

- **Mood tracking** : suivi optionnel de l'humeur/énergie du jour, corrélé aux performances sur les objectifs (à rapprocher du journal quotidien évoqué plus haut).
- **Minuteur intégré** (Pomodoro/Timer) et **accès API** confirmés comme fonctionnalités à garder (déjà listés ci-dessus, inspirés d'autres apps d'habit tracking).

## 8. Modèle de données envisagé (première esquisse)

| Entité | Champs clés | Relations |
| --- | --- | --- |
| `User` | id, email, préférences (plages de dispo, thème) | 1-N vers tout le reste (même en mono-utilisateur, pour anticiper le multi-user) |
| `Task` | id, titre, description, priorité, statut, échéance, durée estimée | N-1 `RecurrenceRule` (optionnel), N-1 `Goal` (optionnel), N-1 `Category` |
| `RecurrenceRule` | id, type (daily/weekly/monthly/custom), paramètres (jours, intervalle), date début/fin | 1-N `TaskOccurrence` |
| `TaskOccurrence` | id, date, statut réel (fait/manqué/reporté), lien vers `Task`/`RecurrenceRule` | N-1 `Task` |
| `Habit` | id, nom, fréquence cible, type de suivi (binaire/quantitatif/échelle), objectif chiffré | 1-N `HabitEntry` |
| `HabitEntry` | id, date, valeur, note | N-1 `Habit` |
| `Goal` | id, nom, priorité, contraintes horaires, fréquence, durée estimée | 1-N `Task`/`Habit`, 1-N `ScheduleSlot` |
| `ScheduleSlot` | id, date/heure début-fin, statut (planifié/verrouillé/fait/manqué), source (auto/manuel) | N-1 `Goal`, N-1 `Task` |
| `Category`/`Tag` | id, nom, couleur | N-N avec `Task`/`Habit` |
| `DailyScore` | id, date, score global, détail par catégorie (JSON) | N-1 `User` |

Ce modèle est indicatif : à affiner lors de la conception technique détaillée (diagramme de classes / schéma relationnel complet).

## 9. Architecture technique

### 9.1 Stack (déjà arrêtée)

- **Backend :** Spring Boot (Maven), **Java 21**, Spring Data JPA, Spring Batch (génération des occurrences récurrentes et **génération du planning en job planifié chaque nuit**, cf. 9.2), Spring Security (JWT).
- **Base de données : PostgreSQL 17.**
- **Mobile :** React Native + Expo.
- **Infra :** Docker Compose (backend, base de données, éventuellement reverse proxy type Traefik/Nginx), monorepo regroupant backend / mobile / infra.
- **Autres choix techniques** (librairies annexes, outils de build, etc.) : laissés libres, sous la seule contrainte que tout reste compatible entre PostgreSQL 17 et Java 21.

### 9.2 Points à trancher

**Décidé :**

- **Backend d'API : GraphQL.** L'utilisateur n'a jamais pratiqué GraphQL et souhaite explicitement l'utiliser pour apprendre — cohérent avec l'objectif pédagogique du projet.
- **Authentification : JWT stateless dans un premier temps**, avec une évolution future envisagée vers OAuth (pour une éventuelle ouverture multi-utilisateur).
- **Génération du planning : job Spring Batch planifié, exécuté chaque nuit** (plutôt qu'une génération synchrone à la demande).

**Encore à trancher :**

- Notifications push mobile : confirmer l'usage d'Expo Notifications.
- Stockage des occurrences récurrentes : génération à la volée vs matérialisation en base.
- Cache (Redis) si les calculs de score/heatmap deviennent coûteux.
- **Client web (ordinateur) :** stratégie à trancher — garder/reprendre le frontend Angular existant (section 13.2) comme client web, migrer vers React Native Web pour mutualiser le code avec le mobile, ou construire une PWA responsive à partir de la même base Expo.

### 9.3 Environnements

- Dev local via Docker Compose.
- CI (GitHub Actions ?) pour build + tests backend et mobile.
- Déploiement sur serveur personnel (self-hosted) — accès via VPN ou reverse proxy sécurisé si exposé sur Internet.

## 10. Exigences non-fonctionnelles

- **Performance :** temps de réponse de l'API < 300 ms pour les opérations courantes (CRUD tâches/habitudes, lecture du planning du jour).
- **Disponibilité :** application personnelle, pas de SLA formel, mais redémarrage automatique des conteneurs (`restart: unless-stopped`).
- **Sécurité :** mots de passe hashés (BCrypt), JWT avec expiration, HTTPS obligatoire si exposé hors réseau local.
- **Sauvegarde :** dump PostgreSQL automatisé et régulier, conservé hors du serveur principal.
- **Portabilité :** tout doit tourner via `docker compose up`, sans dépendance manuelle non documentée.
- **Accessibilité mobile :** usage à une main, actions fréquentes (cocher une tâche) en 1-2 taps maximum.
- **Maintenabilité :** couverture de tests (TDD déjà en usage sur le projet), documentation technique à jour (README, CLAUDE.md existant).

## 11. Priorisation MVP et roadmap

### MVP (V1) — l'essentiel utilisable au quotidien

- CRUD tâches simples + tâches récurrentes (règles basiques : quotidien, hebdo, mensuel).
- CRUD habitudes avec suivi binaire + streaks.
- Vue "Aujourd'hui" (tâches + habitudes du jour).
- Scoring journalier simple + heatmap annuelle basique.
- Application mobile React Native fonctionnelle avec ces écrans.
- Déploiement Docker Compose opérationnel.

### V2 — planification intelligente

- Objectifs → génération automatique de créneaux (algorithme glouton, section 5.4).
- Drag & drop du planning, verrouillage de créneaux.
- Suivi quantitatif des habitudes (pas seulement binaire).
- Notifications/rappels.

### V3 — approfondissement

- Optimisation avancée du placement (score de qualité, équilibrage).
- Statistiques avancées, rétrospectives automatiques.
- Intégration calendrier externe.
- Export/import, API publique documentée.

### V4 — options long terme

- Multi-utilisateur.
- Suggestions par apprentissage des habitudes réelles.
- Widgets natifs, mode hors-ligne complet.

## 12. Risques et points ouverts

- **Complexité de l'algorithme de génération d'emploi du temps** : risque de sur-ingénierie dès la V1 ; recommandation de partir sur une version glouton simple avant d'optimiser.
- **Gestion des occurrences récurrentes** : bien choisir entre calcul à la volée et matérialisation en base, sous peine de complexifier les requêtes de reporting/heatmap plus tard.
- **Définition exacte de la formule de score** : à clarifier (poids par priorité ? par catégorie ? configurable par l'utilisateur ?).
- **Périmètre temps réel** : est-ce qu'une synchronisation multi-appareils temps réel est nécessaire dès le MVP, ou une simple synchro au chargement suffit ?
- **Notifications mobiles** : dépendance à Expo Push Notification service, à valider dans un contexte self-hosted.

**Points à trancher avec l'utilisateur avant de démarrer le développement détaillé** (voir aussi le commentaire ci-dessous).

## 13. État de l'existant (base de code actuelle)

Un backend Spring Boot et un frontend Angular existent déjà et couvrent une partie du périmètre décrit ci-dessus. Point ouvert : possibilité d'écraser l'existant si repartir plus proprement s'avère préférable une fois le périmètr e final arrêté.

### 13.1 Backend — API REST (Spring Boot), fonctionnel

| Domaine | Endpoints | Détail |
| --- | --- | --- |
| Listes | CRUD complet | nom + couleur |
| Tâches | CRUD complet | titre, description, favori, statut, date objectif, récurrence embarquée, liste, sous-tâches, rappels, dates création/complétion auto-gérées |
| Vues filtrées | Important, Planifié | Important = favoris toutes listes ; Planifié = tâches ponctuelles triées par date objectif |
| Sous-tâches | CRUD | rattachées à une tâche |
| Rappels | Create/List/Delete (pas d'update) | date-heure seule, aucune notification réelle envoyée |
| Occurrences | Lecture par date (génération à la volée), mise à jour | pas d'occurrences pré-créées : calculées à la demande |
| Récurrence | DAILY, BUSINESS\_DAYS, WEEKLY, MONTHLY\_FIXED, MONTHLY\_WEEKDAY | conforme au périmètre défini en section 3 |
| Score du jour | Lecture par date | moyenne des scores d'occurrences récurrentes du jour |
| Règle de non-report | implémentée | une occurrence manquée n'est pas reportée ; les tâches ponctuelles restent visibles en retard |
| Données de démo | seed automatique si base vide | 3 listes, 4 tâches dont 2 récurrentes, sous-tâches, 1 rappel |

Dette technique connue : pas de couche DTO/validation, pas d'authentification, CORS ouvert à tous — à trancher (cf. section 9.2 et 12).

### 13.2 Frontend — Angular, 3 routes

- **Ma journée** (`/today`) : occurrences + tâches du jour (coche/décoche), score du jour affiché en %. Pas de filtre par liste, pas d'édition/suppression depuis cette vue.
- **Explorer** (`/explore`) : tâches importantes / planifiées-en retard / toutes, en lecture seule (aucune interaction).
- **Créer** (`/create`) : création de liste et de tâche (5 des 6 types de récurrence exposés dans le formulaire, MONTHLY\_WEEKDAY absent), case favori.

### 13.3 Écarts identifiés entre code, spec et README

| Écart | État |
| --- | --- |
| Édition/suppression de tâche, liste, sous-tâche, rappel côté UI | Absent (API prête, pas d'UI) |
| Saisie des sous-tâches/rappels à la création | Absent (modèle prêt, pas de champ formulaire) |
| Sélecteur de jours pour récurrence hebdomadaire | Absent (le backend attend une chaîne CSV type `MONDAY,WEDNESDAY`) |
| Vue "Listes" (par liste) | Absente : aucune route ni composant |
| Calendrier des objectifs / heatmap | Absent : seul le score du jour est affiché, sans vue mensuelle |
| Mode sombre | Non implémenté |
| Authentification / accès distant / HTTPS | Non commencé |
| Notifications de rappels | Non implémenté (aucun envoi réel, ni push ni email) |
| App mobile React Native | N'existe pas dans le dépôt actuel malgré la mention en README/docker-compose |
| Glisser-déposer (réordonner/changer de liste) | Absent (optionnel) |
| Historique/statistiques au-delà du score du jour | Absent |

Cette base « fait / partiellement fait / pas commencé » sert de point de départ pour prioriser la roadmap (section 11).
