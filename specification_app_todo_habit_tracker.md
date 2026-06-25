# Spécification fonctionnelle — Application Todo-list / Habit Tracker

## 1. Présentation générale
Application personnelle (mono-utilisateur) combinant **gestionnaire de tâches** et **suivi d'habitudes récurrentes**, avec une interface graphique sobre et minimaliste (inspiration : Microsoft To Do / TickTick).
Hébergée soi-même (self-hosted), accessible depuis un ordinateur et depuis un téléphone.

---

## 2. Modèle de données

### 2.1 Liste (List)
| Champ | Type | Description |
|---|---|---|
| id | UUID | identifiant |
| nom | string | ex: "Perso", "Boulot", "Ménage" |
| couleur / icône | string (optionnel) | personnalisation visuelle |

### 2.2 Tâche (Task)
| Champ | Type | Description |
|---|---|---|
| id | UUID | identifiant |
| liste_id | FK | liste d'appartenance |
| titre | string | obligatoire |
| description / note | text | optionnel |
| favori | bool | affichée dans la vue "Important" |
| statut | enum | à faire / faite |
| date_objectif | date | date d'échéance (one-shot) |
| récurrence | object\|null | voir §3 |
| rappels | liste\<Rappel\> | voir §2.4 |
| sous_tâches | liste\<Sous-tâche\> | voir §2.3 |
| date_création | datetime | |
| date_complétion | datetime\|null | |

### 2.3 Sous-tâche (Subtask)
| Champ | Type | Description |
|---|---|---|
| id | UUID | |
| tâche_id | FK | |
| titre | string | |
| statut | bool | faite / non faite |

### 2.4 Rappel (Reminder)
| Champ | Type | Description |
|---|---|---|
| id | UUID | |
| tâche_id | FK | |
| date_heure | datetime | moment de la notification |

### 2.5 Occurrence (pour tâches récurrentes)
Une tâche récurrente génère une **occurrence** par date prévue (ex: "Faire du sport" tous les lundis → une occurrence chaque lundi). Chaque occurrence a son propre statut et son propre score (voir §4), indépendamment des occurrences passées ou futures.

| Champ | Type | Description |
|---|---|---|
| id | UUID | |
| tâche_id | FK | |
| date | date | date de l'occurrence |
| statut | bool | réalisée / non réalisée |
| sous_tâches_complétées | int | snapshot du jour (si sous-tâches) |

---

## 3. Récurrence

Types de récurrence supportés :
- **Quotidienne**
- **Hebdomadaire** (choix des jours : ex. lun/mer/ven)
- **Jours ouvrés** (lun→ven)
- **Mensuelle** (jour fixe du mois, ex. le 5, ou "le 2e mardi du mois")

### Règle de non-report (point clé du cahier des charges initial)
- **Tâche récurrente non terminée à la date prévue** → elle **n'est pas reportée** au lendemain. Elle est simplement comptée comme "non réalisée" pour ce jour-là (score = 0, voir §4), et une nouvelle occurrence apparaîtra normalement à la prochaine date prévue par la récurrence.
- **Tâche non récurrente (one-shot) non terminée à sa date objectif** → elle **reste affichée** comme "en retard" jusqu'à ce qu'elle soit complétée ou supprimée (comportement classique d'une todo-list).

---

## 4. Système de score d'objectifs (`score_obj`)

Calculé **uniquement à partir des tâches récurrentes** du jour (les tâches one-shot n'entrent pas dans ce calcul).

- Score d'une occurrence sans sous-tâche :
  - Réalisée → **1**
  - Non réalisée → **0**
- Score d'une occurrence avec sous-tâches :
  - `nombre de sous-tâches complétées / nombre total de sous-tâches`
- Score du jour `score_obj` :
  - `somme des scores de toutes les occurrences récurrentes du jour / nombre d'occurrences récurrentes du jour`
- Cas particulier : si aucune tâche récurrente n'est prévue ce jour-là → le jour est neutre (pas de couleur), pour ne pas fausser la moyenne visuelle.

### Vue "Calendrier des objectifs"
Calendrier mensuel où chaque jour passé est colorié selon son `score_obj` :
- score = 1 → vert
- score = 0 → rouge
- valeurs intermédiaires → dégradé (ex. orange/jaune)

---

## 5. Vues de l'application

| Vue | Contenu |
|---|---|
| **Ma Journée** | Toutes les tâches dues aujourd'hui, toutes listes confondues (one-shot + occurrences récurrentes du jour) |
| **Important** | Toutes les tâches marquées favori, toutes listes confondues |
| **Planifié** | Tâches **non récurrentes** à venir et en retard (les tâches récurrentes ne sont pas listées occurrence par occurrence ici, pour éviter le bruit visuel) |
| **Listes** | Vue par liste (Perso / Boulot / Ménage / listes personnalisées) |
| **Calendrier objectifs** | Heatmap mensuelle du `score_obj` (voir §4) |

---

## 6. Fonctionnalités CRUD
- Créer / renommer / supprimer une liste
- Créer / éditer / supprimer une tâche (titre, description, date objectif, récurrence, rappels, sous-tâches, favori)
- Cocher / décocher une tâche ou une sous-tâche
- Glisser-déposer (optionnel) pour réordonner ou changer de liste

---

## 7. Interface
- Design sobre, épuré, fond clair par défaut
- **Suggestion** : prévoir un mode sombre (non demandé initialement mais standard sur ce type d'app)
- Responsive (utilisable aussi bien sur grand écran que sur mobile)

---

## 8. Points non précisés dans la demande initiale — à trancher

Ces points ne sont pas anodins pour une IA qui va construire l'app ; je les ajoute en suggestion :

1. **Authentification** : même mono-utilisateur, si l'app est accessible depuis l'extérieur du réseau local (téléphone hors wifi domestique), il faut au minimum un mot de passe / token. Sans ça, l'app est exposée publiquement.
2. **Notifications des rappels** : web push (notification navigateur), notification mobile native, ou simple e-mail ? Le choix impacte fortement la stack technique.
3. **Accès depuis le téléphone hors domicile** : reverse proxy avec HTTPS (ex. Caddy/Traefik) ou VPN type Tailscale/WireGuard — à choisir selon le niveau de sécurité souhaité.
4. **Sauvegarde / export des données** (backup automatique de la base, export JSON/CSV).
5. **Historique / statistiques** : au-delà du score du jour, un graphique de progression du `score_obj` sur la semaine/mois pourrait être utile.
6. **Fuseau horaire** : à fixer si les rappels doivent être précis à l'heure.

---

## 9. Stack technique retenue

| Composant | Choix |
|---|---|
| Frontend mobile | **React Native** (app native) |
| Backend | **Java Spring Boot** (API REST) |
| Base de données | **PostgreSQL** |
| Conteneurisation | **Docker Compose** |

### 9.1 Architecture de déploiement
- **Backend (Spring Boot)** : conteneurisé, exposé via une API REST (idéalement documentée avec OpenAPI/Swagger pour faciliter le développement du frontend)
- **PostgreSQL** : conteneurisé, avec un **volume Docker nommé** pour la persistance des données entre redémarrages/mises à jour
- **(Optionnel) Reverse proxy** (Traefik ou Caddy) : conteneurisé également, pour exposer l'API en HTTPS si l'app doit être utilisable depuis le téléphone en dehors du réseau local

### 9.2 Point important — App mobile native vs Docker
⚠️ Une app **React Native** n'est pas "lancée dans Docker" comme un service web : elle est **compilée** (APK pour Android / IPA pour iOS) puis **installée directement sur le téléphone**. Docker Compose ne gère ici que le **backend Spring Boot** et la **base de données PostgreSQL** (ce sont les seuls éléments réellement "serveur").
Concrètement :
1. Le backend + la base tournent sur ta machine/serveur (ex. Raspberry Pi, NAS, VPS) via `docker compose up`.
2. L'app React Native, une fois installée sur ton téléphone, communique avec ce backend via son adresse IP/domaine (réseau local par défaut, ou via le reverse proxy si accès distant souhaité).
3. Pendant le développement, on peut utiliser **Expo** pour tester l'app rapidement sur le téléphone sans build complet à chaque modification.

### 9.3 Accès depuis le téléphone hors réseau domestique
Comme noté en §8.3, il faudra choisir entre :
- un **reverse proxy + HTTPS** (domaine exposé sur internet, avec authentification — voir §8.1), ou
- un **VPN** (Tailscale/WireGuard) qui évite d'exposer le backend publiquement et simplifie la sécurité.
