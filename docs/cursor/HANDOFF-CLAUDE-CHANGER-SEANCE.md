# HANDOFF Claude → Cursor (et demande à Mistral Sport) — « Changer ma séance » sans assistant

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor ni dans le laboratoire. Statut : **livré, non
audité, non intégré**. Présentation pure : aucun moteur, aucune persistance, aucun appel à l'assistant.

## 1. Constat (bêta 0.46, retour propriétaire)

Changer la séance du jour passe aujourd'hui par l'Assistant (Gemma) : « Adapte ma séance » → `AssistantTurnPlanner.adapt`
→ `Coach.build` avec `coachMaxMinutes`. Il n'existe **aucun** chemin direct. Parcours voulu : **Aujourd'hui → Changer ma
séance → Musculation → Full Body → 45 minutes → proposition prête**, sans modèle de langue.

## 2. Ce qui est livré (Claude)

| Élément | Fichier | Rôle |
| --- | --- | --- |
| Scène `SessionSwitch` | `experience-2027/…/training/SessionSwitch.kt` | ordonne les questions (sport → type → durée → proposition), garde les réponses, **passe une étape à un seul choix** (dite dans le fil), retour à la dernière question posée, états de la proposition (`Preparing`, `Ready`, `None`) |
| `SessionSwitch2027(scene, onTile, onBack, onStart, onDetail, onKeep)` | `app-ui/…/adaptive/SessionSwitch2027.kt` | une question par écran ; tuiles ≥ 72 dp ; durées « 45 / min » ; fil « Musculation · Full Body · 45 min » ; progression « Question 2 sur 3 » ; « Garder <séance prévue> » à chaque étape ; choix indisponible visible, désactivé, avec sa raison ; avancer par la droite, revenir par la gauche (rien en mouvement réduit) |

Trois touchers du sport à la proposition. Aucune durée inventée : la proposition affiche la durée **estimée par le
moteur** (« ≈ 44 min »), pas celle demandée.

## 3. Demande de capacité à Mistral Sport (moteur)

Une fonction pure, sans modèle de langue, qui alimente la scène :

```kotlin
// Catalogue : ce que le moteur sait proposer aujourd'hui (douleurs, matériel, lieux, objectifs pris en compte).
fun switchCatalog(world: …): List<SwitchSport>            // types et durées par sport ; indisponible = raison en français
// Proposition : la meilleure séance pour ces trois réponses, ou la raison de son absence.
fun switchProposal(world: …, sport: String, type: String, minutes: Int): SwitchProposal  // Ready | None
```

- `Ready` : nom de la séance, durée estimée (`TrajectorySession.estimatedMinutes`), intensité, blocs dans l'ordre,
  trois exercices marquants avec leur dose (espaces insécables : `4 × 6`), une phrase « pourquoi » facultative.
- `None` : la raison (« Aucune séance Full Body de 20 min ne respecte la douleur au genou »).
- Base possible : le chemin d'`AssistantTurnPlanner.adapt` (`Coach.build` avec `coachMaxMinutes`), plus un filtre par
  sport et par type. Les douleurs **ouvertes** du journal s'appliquent comme aujourd'hui ; l'écran n'en ajoute aucune.

## 4. Raccordement (Cursor)

1. Aujourd'hui : action « Changer ma séance » sous le héros de la séance du jour (`Today2027`), qui ouvre
   `SessionSwitch2027` en page (pile d'Aujourd'hui, `depthTransition`) — **jamais** l'Assistant.
2. Hôte : `var choice by rememberSaveable(stateSaver) { … }` ; `SessionSwitch.pickSport / pickType / pickMinutes / back`
   comme `SessionSwitchDemoHost` (sources de test) ; à `SwitchStep.PROPOSAL`, lancer `switchProposal` hors du fil
   principal et passer `Preparing` puis le résultat.
3. `onStart` : démarre la séance proposée (même chemin que « Commencer » de la séance du jour) ; `onDetail` : ouvre
   l'aperçu existant (`TrainingPreview2027`) ; `onKeep` / retour à la première étape : ferme sans rien écrire.
4. Remplacer la séance prévue n'écrit rien tant que la séance n'est pas commencée (D6) ; une fois commencée, la
   séance prévue reste « prévue » au journal (pas « annulée ») — états `ActivityOutcome`.

## 5. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `SessionSwitchTest` (4) : chemin du propriétaire (questions, fil, indisponible dit, préparation, prête) ; étape à un seul choix passée en avant et en arrière ; retour qui garde les réponses ; durées écrites | JVM | 4 / 4 |
| `SessionSwitch2027JourneyTest` (3) : trois touchers jusqu'à « Proposition prête », « Commencer » ≥ 52 dp ; retour et fermeture, type unique passé, « Garder … » ; indisponibles inertes et dits, 360 dp × 200 %, clair et sombre, rien de coupé, « Rien ne tient » → « Modifier mes choix » | Robolectric SDK 34 | 3 / 3 |
| Captures `switch-*` ([évidence](../evidence/claude-l-cl-16/README.md)) | Robolectric | relues |
| Moteur réel, Aujourd'hui raccordé, TalkBack parlé, Galaxy | — | **non exécuté** (capacité Mistral, raccord Cursor) |

Le catalogue et la proposition des tests sont de **démonstration** (`SessionSwitchDemo`, sources de test) : rien de
cela n'entre dans le produit.
