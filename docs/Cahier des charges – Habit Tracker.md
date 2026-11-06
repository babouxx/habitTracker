# Cahier des charges – Habit Tracker

2026-09-18 · @Someone · mis à jour le 2026-11-06

## 1. Contexte et objectifs

Ce document a pour but de cadrer les besoins fonctionnels et techniques d'une application personnelle de type **habit tracker / gestion de productivité**, avant le développement.

**Objectif principal :** disposer d'un outil unique, auto-hébergé, qui combine :

- la gestion de tâches ponctuelles (TODO) ;
- le suivi d'habitudes répétitives dans le temps ;
- la génération automatique d'un emploi du temps basé sur des objectifs définis par l'utilisateur (prévue en V2).

**Contexte technique :** Spring Boot + PostgreSQL (backend), React Native/Expo (client unique mobile et web), déploiement via Docker Compose, en monorepo (backend, mobile, infra).

**Mention « non livré » :** une exigence ainsi marquée reste voulue, mais n'existe pas encore dans l'application. Tout le reste de ces sections décrit ce que l'application fait aujourd'hui, sauf la section 5, entièrement prévue pour plus tard. L'état détaillé est en section 13.

> **Principe directeur (contrainte UX majeure) :** l'application doit rester la plus simple et rapide possible à utiliser au quotidien — remplir ses métriques ne doit jamais être perçu comme fastidieux. Streaks, badges et récompenses doivent rendre l'usage addictif (au sens positif) : le but est de maximiser le taux de complétion des objectifs et d'éviter le décrochage de l'utilisateur.

> **Objectif pédagogique (point important) :** au-delà de la création de l'application elle-même, ce projet vise avant tout à **apprendre** (infrastructure, code, nouvelles technologies). Les choix techniques doivent donc rester le plus pédagogiques possible, y compris quand ils ne sont pas les plus simples ou les plus rapides à mettre en œuvre.

## 2. Vision produit et cas d'usage

L'application doit répondre à un besoin quotidien simple : **"qu'est-ce que je dois faire aujourd'hui, et est-ce que je tiens mes objectifs sur la durée ?"**

Exemple de scénario d'usage type :

1. L'utilisateur définit une habitude (« faire du sport 3x/semaine », « lire 20 min/jour ») ou une tâche (« réviser le projet X »).
2. L'application propose automatiquement des créneaux dans l'emploi du temps pour atteindre cet objectif (non livré, V2).
3. Chaque jour, l'utilisateur consulte « Ma journée » : tâches dues ou en retard, rappels arrivés à échéance, habitudes prévues, et plus tard les créneaux planifiés.
4. Il coche ce qu'il a fait ; l'app calcule un score et met à jour les statistiques/heatmap.
5. En cas d'échec répété sur une habitude, l'app peut proposer un ajustement : créneau différent, fréquence réduite, rappel supplémentaire (non livré).

**Utilisateurs cibles :** usage strictement personnel dans un premier temps (mono-utilisateur), avec une architecture qui n'exclut pas un futur multi-utilisateur.

**Compatibilité multi-appareils :** l'application est utilisable sur **ordinateur, tablette et mobile** grâce à un client Expo unique, avec des onglets en bas sur téléphone et une barre latérale à partir de 1024 px.

## 3. Fonctionnalités – Tâches TODO

Une tâche se fait une seule fois : elle ne se répète pas et ne peut pas être manquée. Elle reste visible jusqu'à être réglée (faite ou abandonnée), et son échéance reste modifiable. Tout ce qui se répète est une habitude (section 4).

### 3.1 Tâches ponctuelles

- Titre, description, priorité (basse/moyenne/haute/urgente), catégorie, statut (à faire / en cours / fait / abandonné).
- Échéance optionnelle : date et heure précises, avant la fin du mois, ou avant la fin de l'année.
- Rappel optionnel à une date et une heure (section 3.2).
- Sous-tâches (checklist imbriquée).
- Tags transverses (non livré : ils se créent dans l'app mais ne se rattachent pas encore à une tâche).
- Pièces jointes / notes libres (non livré).
- Estimation de durée pour aider au placement dans l'emploi du temps, cf. section 5 (non livré).

### 3.2 Rappels

- Sur téléphone : notification locale à l'heure du rappel, sans service externe.
- Sur le web : section Rappels de « Ma journée », qui se met à jour chaque minute tant que l'écran reste ouvert.
- Pas de push serveur.

### 3.3 Organisation

- Listes : écran qui regroupe les tâches par catégorie.
- Vues « Ma journée », « À venir », « En retard », « Toutes ».
- Filtres et tri par priorité, tag ou échéance (non livré : seuls les filtres de vue ci-dessus existent).
- Tâches liées à un objectif, cf. section 5 (non livré).

**Écran principal :** la vue par défaut de l'application est « **Ma journée** », regroupant les tâches dues ou en retard, les rappels et les habitudes du jour, avec le score du jour et un ajout rapide de tâche. Le remplissage (cocher un élément) doit être aussi rapide et fluide que possible (idéalement 1 tap) : la coche est immédiate, sans attendre la réponse du serveur.

## 4. Fonctionnalités – Suivi des habitudes (tracking)

Une « habitude » se répète et peut être manquée. C'est elle qui porte les streaks et les gels, contrairement à une tâche (section 3).

### 4.1 Définition d'une habitude

- Nom, catégorie (santé, sport, apprentissage, travail, bien-être…), fréquence cible (section 4.7).
- Objectif : fait/pas fait, au moins une valeur (ex. 10 000 pas/jour), au plus une valeur (ex. 2 cafés/jour) ou une durée en minutes (ex. 30 min de lecture).
- Pour un objectif « au plus », un jour sans saisie est réussi.
- Suivi par échelle, ex. humeur 1-5 (non livré).
- Une habitude peut être mise en pause et réactivée.

### 4.2 Suivi et historique

- Enregistrement quotidien rapide : un tap pour marquer fait, ou la valeur saisie directement sur la ligne.
- Historique de l'année consultable par habitude, sous forme de heatmap.
- **Streaks** : streak actuel + meilleur streak, comptés en jours pour une habitude quotidienne et en semaines pour une habitude « N fois par semaine ». Les autres fréquences n'ont pas de streak.
- Taux de réussite sur une période, 7j / 30j / 90j / année (non livré).
- Notes/journal optionnel associé à chaque entrée, « pourquoi ça n'a pas été fait » (non livré : l'API l'accepte, aucun écran ne le propose).

### 4.3 Visualisation

- Heatmap type "GitHub contributions" par habitude et globale (cf. section 6).
- Graphiques de tendance, évolution du taux de complétion dans le temps (non livré).
- Vue calendrier avec code couleur par niveau de complétion (non livré).

### 4.4 Motivation

- Rappels/notifications configurables par habitude (non livré : les rappels ne concernent que les tâches).
- Badges/récompenses pour les paliers de streaks, 7j, 30j, 100j… (non livré).
- Comparaison période actuelle vs période précédente (non livré).

### 4.5 Catégories et objectifs multi-métriques

- Catégories personnalisables par l'utilisateur.
- Catégories suggérées par défaut : travail/scolaire, sport, diète/alimentation, écrans, autres (non livré).
- Un objectif peut suivre **plusieurs métriques à la fois** plutôt qu'une seule, ex. courir 5 km, boire moins de X cafés/semaine, limiter le temps d'écran quotidien (non livré).

### 4.6 Système de "gel" de streak (freeze)

- Tous les **6 jours de streak**, l'utilisateur gagne un **gel** (stock maximum : 2).
- Si un jour l'objectif n'est pas rempli, le job nocturne consomme automatiquement un gel pour **préserver la streak** au lieu de la casser.
- Le **meilleur streak** (record) reste conservé en mémoire même après la fin d'une série en cours.

### 4.7 Fréquence et récurrence

- Fréquences disponibles : tous les jours, jours précis de la semaine (ex. lun/mer/ven), N jours par semaine, jour fixe du mois, tous les N jours.
- Aucune occurrence n'est pré-générée : la saisie du jour est écrite à l'action de l'utilisateur, ou par le job nocturne à la clôture du jour.
- **Règle de non-report :** une habitude manquée n'est pas reportée au lendemain. Le jour est marqué manqué, ou couvert par un gel.

Reprises de l'ancienne récurrence des tâches, toutes non livrées (V2+) :

- Mensuelle en « n-ième jour de la semaine » (le moteur backend la gère, le formulaire ne la propose pas).
- Basée sur un compteur, ex. « tous les 3 jours après la dernière fois ».
- Modifier ou supprimer **un seul jour** sans casser la règle générale (comme Google Calendar).
- Historique conservé même après modification de la règle, pour ne pas fausser les stats passées.
- Fin de récurrence : date de fin ou nombre d'occurrences (la date de fin existe dans l'API, sans écran).

## 5. Fonctionnalités – Génération intelligente de l'emploi du temps

C'est la fonctionnalité différenciante : transformer des **objectifs** en **créneaux concrets** dans un planning. Toute cette section est non livrée et prévue à partir de la V2.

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

- **Niveau 1 (V2 de la roadmap) :** placement glouton (premier créneau libre qui convient), sans réel optimisateur.
- **Niveau 2 (V3) :** score de qualité de placement (préférences horaires respectées, équilibrage des jours).
- **Niveau 3 (V4, option avancée) :** apprentissage des habitudes réelles de l'utilisateur (heures où les tâches sont le plus souvent réellement accomplies) pour affiner les suggestions futures.

### 5.5 Indisponibilités et préférences horaires

- L'utilisateur peut renseigner des **moments d'indisponibilité** (cours, travail, etc.) ; l'algorithme de génération **doit obligatoirement s'y adapter** (contrainte dure, jamais de placement dessus).
- Pour chaque tâche/objectif, l'utilisateur peut préciser soit une **heure précise**, soit un **moment de la journée** (matin/midi/soir) — dans ce second cas, l'application choisit elle-même l'heure exacte dans la plage correspondante.

## 6. Fonctionnalités – Scoring et visualisation (heatmap)

### 6.1 Scoring journalier

- Score du jour = moyenne pondérée de la complétion des tâches et habitudes du jour, normalisée sur 100.
- Pondération par priorité (basse 1, moyenne 2, haute 3, urgente 4) et par catégorie (1 par défaut), configurable dans la configuration du serveur. Pas de réglage dans l'app.
- Une tâche compte le jour de son échéance, au prorata de ses sous-tâches si elle en a.
- Un élément abandonné, sauté ou couvert par un gel est neutre : il ne pénalise pas.
- Un jour sans rien de prévu n'a pas de score : il vaut `null`, jamais 0.
- Malus optionnel pour tâche en retard/manquée (non livré).

### 6.2 Agrégations

- Moyenne annuelle des jours notés, affichée dans Stats.
- Score hebdomadaire / mensuel (non livré).
- Comparaison par catégorie, ex. "score sport" vs "score travail" (non livré).
- Tendance, progression/régression sur N semaines (non livré).

### 6.3 Heatmap

- Heatmap annuelle façon GitHub (un carré par jour, intensité de couleur = score du jour).
- Heatmap par habitude individuelle.
- Cliquer sur un jour de la heatmap annuelle → détail des tâches/habitudes du jour.

### 6.4 Autres visualisations possibles (non livré)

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
- **Objectifs à long terme / projets** : décomposition d'un objectif annuel en jalons, puis en tâches et habitudes.
- **Export/import** des données (CSV/JSON) pour sauvegarde ou analyse externe.
- **API documentée** pour scripts personnels ou intégrations futures (Home Assistant, etc.). L'API est en GraphQL ; GraphiQL n'est disponible qu'en développement.
- **Mode hors-ligne** sur mobile avec synchronisation différée.
- **Personnalisation des couleurs** de la heatmap. Le mode sombre est livré et suit le réglage de l'appareil.
- **Système de tags transverses** (tâches, habitudes et objectifs partagent les mêmes tags pour des vues croisées).
- **Rétrospective automatique** (résumé hebdo/mensuel généré : points forts, points à améliorer).
- **Synchronisation temps réel** entre appareils. Aujourd'hui, les écrans se rechargent à l'ouverture, et « Ma journée » chaque minute.
- **Intégration calendrier externe** (lecture seule au début) pour éviter les conflits avec des événements existants.
- **Assistant IA optionnel** : suggestions de réorganisation du planning ou d'ajustement des objectifs en fonction des taux de réussite constatés.

**Idées complémentaires retenues après échange :**

- **Mood tracking** : suivi optionnel de l'humeur/énergie du jour, corrélé aux performances sur les objectifs (à rapprocher du journal quotidien évoqué plus haut).
- **Minuteur intégré** (Pomodoro/Timer) et **accès API** confirmés comme fonctionnalités à garder (déjà listés ci-dessus, inspirés d'autres apps d'habit tracking).

## 8. Modèle de données

| Entité | Champs clés | Relations |
| --- | --- | --- |
| `User` | id, email, fuseau horaire | 1-N vers tout le reste (même en mono-utilisateur, pour anticiper le multi-user) |
| `RefreshToken` | hash du jeton, expiration | N-1 `User` |
| `Task` | id, titre, description, priorité, statut, échéance, type d'échéance (exacte/fin de mois/fin d'année), rappel | N-1 `Category` (optionnel), N-N `Tag`, 1-N `Subtask` |
| `Subtask` | id, titre, fait, position | N-1 `Task` |
| `Habit` | id, nom, objectif (binaire/au moins/au plus/durée), valeur cible, unité, N fois par semaine, active, streak actuel, meilleur streak, stock de gels | N-1 `RecurrenceRule`, N-1 `Category` (optionnel), 1-N `HabitEntry` |
| `RecurrenceRule` | id, type (daily/weekly/monthly/custom), paramètres (jours, intervalle), date début/fin | 1-N `Habit` |
| `HabitEntry` | id, date, statut (fait/manqué/sauté/gelé), valeur, note | N-1 `Habit` |
| `Category`/`Tag` | id, nom, couleur | 1-N `Category` vers `Task`/`Habit`, N-N `Tag` avec `Task` |
| `DailyScore` | date, score global | N-1 `User` |
| `Goal` | id, nom, priorité, contraintes horaires, durée estimée | Table créée, inutilisée jusqu'à la V2 |
| `ScheduleSlot` | id, date/heure début-fin, statut (planifié/verrouillé/fait/manqué), source (auto/manuel) | Prévu en V2, aucune table à ce jour |

La référence exacte est le schéma Flyway, dans `backend/src/main/resources/db/migration/`.

## 9. Architecture technique

### 9.1 Stack (déjà arrêtée)

- **Backend :** Spring Boot (Maven), **Java 21**, Spring Data JPA, Spring Batch (job nocturne de 02:30, heure de Paris : clôture des jours d'habitude et du score ; la **génération du planning** s'y ajoutera en V2, cf. 9.2), Spring Security (JWT).
- **Base de données : PostgreSQL 17.**
- **Client :** React Native + Expo, un seul code pour iOS, Android et web.
- **Infra :** Docker Compose (backend, base de données, client web, sauvegarde), monorepo regroupant backend / mobile / infra. Accès par Tailscale, sans port ouvert sur Internet. Caddy reste en réserve si un accès public devient nécessaire.
- **Autres choix techniques** (librairies annexes, outils de build, etc.) : laissés libres, sous la seule contrainte que tout reste compatible entre PostgreSQL 17 et Java 21.

### 9.2 Points à trancher

**Décidé :**

- **Backend d'API : GraphQL.** L'utilisateur n'a jamais pratiqué GraphQL et souhaite explicitement l'utiliser pour apprendre — cohérent avec l'objectif pédagogique du projet.
- **Authentification : JWT stateless dans un premier temps**, avec une évolution future envisagée vers OAuth (pour une éventuelle ouverture multi-utilisateur).
- **Génération du planning : job Spring Batch planifié, exécuté chaque nuit** (plutôt qu'une génération synchrone à la demande), à partir de la V2.
- **Client web : build web d'Expo**, sans frontend séparé.
- **Occurrences récurrentes : supprimées.** Les tâches ne se répètent plus, et les habitudes n'ont pas d'occurrences pré-générées.
- **Rappels : notification locale** avec Expo Notifications, sans push serveur.

**Encore à trancher :**

- Notifications push serveur, si un besoin apparaît en V2.
- Cache (Redis) si les calculs de score/heatmap deviennent coûteux.

### 9.3 Environnements

- Dev local via Docker Compose.
- CI GitHub Actions pour build + tests backend et mobile.
- Déploiement sur serveur personnel (self-hosted), accès via le VPN Tailscale. Voir `infra/README.md`.

## 10. Exigences non-fonctionnelles

- **Performance :** temps de réponse de l'API < 300 ms pour les opérations courantes (CRUD tâches/habitudes, lecture du planning du jour).
- **Disponibilité :** application personnelle, pas de SLA formel, mais redémarrage automatique des conteneurs (`restart: unless-stopped`).
- **Sécurité :** mots de passe hashés (BCrypt), JWT avec expiration, refresh token en rotation. Le trafic passe par le réseau chiffré Tailscale ; HTTPS devient obligatoire si l'application est exposée sur Internet.
- **Sauvegarde :** dump PostgreSQL automatisé et régulier, conservé hors du serveur principal.
- **Portabilité :** tout doit tourner via Docker Compose (`infra/compose.yaml`), sans dépendance manuelle non documentée.
- **Accessibilité mobile :** usage à une main, actions fréquentes (cocher une tâche) en 1-2 taps maximum.
- **Maintenabilité :** couverture de tests (TDD déjà en usage sur le projet), documentation technique à jour (README).

## 11. Priorisation MVP et roadmap

### MVP (V1) — l'essentiel utilisable au quotidien

- CRUD tâches ponctuelles, avec échéance, rappel et sous-tâches.
- CRUD habitudes, suivi binaire et chiffré, streaks et gels.
- Vue "Ma journée" (tâches + habitudes du jour).
- Scoring journalier simple + heatmap annuelle basique.
- Application Expo mobile et web fonctionnelle avec ces écrans.
- Authentification JWT.
- Déploiement Docker Compose opérationnel.

La V1 est livrée, à l'exception de la mise en place sur le serveur (Tailscale et destination externe des sauvegardes).

### V2 — planification intelligente

- Objectifs → génération automatique de créneaux (algorithme glouton, section 5.4).
- Drag & drop du planning, verrouillage de créneaux.
- Rappels d'habitude.
- Récurrences avancées des habitudes (section 4.7).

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

- **Complexité de l'algorithme de génération d'emploi du temps** : risque de sur-ingénierie dès sa première version ; recommandation de partir sur une version glouton simple avant d'optimiser.
- **Formule de score** : poids par priorité et par catégorie, réglés côté serveur (section 6.1). Reste à décider si l'utilisateur doit pouvoir les régler dans l'app.
- **Périmètre temps réel** : la synchronisation au chargement suffit pour la V1, le temps réel reste une idée (section 7).
- **Notifications push** : dépendance à Expo Push Notification service, à valider dans un contexte self-hosted si le push devient nécessaire.

## 13. État de l'existant (base de code actuelle)

Le backend et le client ont été réécrits en v2. L'ancien backend REST et l'ancien frontend n'existent plus.

### 13.1 Livré

| Domaine | État |
| --- | --- |
| Authentification | Inscription, connexion, déconnexion, refresh token. L'inscription peut être fermée par configuration. |
| Tâches | Création, édition, suppression, sous-tâches, échéances, rappels. |
| Habitudes | Création, édition, pause, tous les objectifs de la section 4.1, streaks, gels. |
| Ma journée | Coche optimiste, saisie de valeur, ajout rapide, rappels, tâches en retard, score. |
| Listes | Création de catégories et de tags, tâches regroupées par catégorie. |
| Stats | Heatmap annuelle, moyenne, détail d'un jour. |
| Job nocturne | Clôture des jours d'habitude, gels, score de la veille, relançable sans doublon. |
| Interface | Mode sombre automatique, navigation adaptée à la largeur. |
| Infra | Docker Compose dev et prod, CI backend et mobile, sauvegarde restic quotidienne. |

### 13.2 Écarts restants

| Écart | État |
| --- | --- |
| Tags sur une tâche | Le backend gère l'association à la création, mais aucun écran ne la propose et elle n'est pas modifiable ensuite. |
| Suppression d'une catégorie, d'un tag ou d'une habitude | Absente de l'API et de l'app. Une habitude peut seulement être mise en pause. |
| Déploiement serveur | Tailscale et destination externe des sauvegardes restent à configurer. |
| Table `goal` | Créée mais inutilisée jusqu'à la V2. |

Les autres manques sont marqués « non livré » dans les sections concernées.

## 14. Identité visuelle « Guichet » (à venir)

L'identité de l'application est spécifiée mais pas encore implémentée. Son principe : papier de formulaire, encre violette, et un cachet dateur à chaque action accomplie. Une fois livrée, elle remplacera notamment les carrés colorés de la heatmap (section 6.3) par des points d'encre, et la coche par un tampon.

Référence : [spec de l'identité Guichet](./superpowers/specs/2026-11-06-identite-guichet-design.md).
