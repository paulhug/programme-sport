# HANDOFF Claude → Cursor (et constats pour Mistral Lab) — fidélité du journal et des réalisations

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor ni dans le laboratoire. Statut : **livré, non
audité, non intégré**. Référence sportive : lab `mistral/sport-hardening-2027` `525746d` (L-ML-08/09/10, PRÊT À
INTÉGRER). `SessionReducer`, `ActivityFacts`, les moteurs, le stockage et la branche Cursor ne sont pas modifiés.

## 1. Ce qui a été inspecté

| Élément | Où | Constat |
| --- | --- | --- |
| `ActivityFacts` (isCompleted, setsAreFacts, isObserved, isIntent), `ActivityState` à 7 valeurs, `Activity.corrected` | lab `525746d` | sémantique claire ; **non encore présente** sur `claude/…` ni sur `cursor/…` (3 états) |
| `JournalScenes.stateFr` / badges, `SportHistory` | lab `525746d` | 7 libellés distincts, badge « corrigée » ; **constats M1 et M2** ci-dessous |
| Écran Journal `docs/ui-deliverables/ActivityJournal2027.kt` (R23) | lab `525746d` | **constats M3 à M6** ci-dessous |
| Consommateurs Experience (Claude) | `experience-2027`, `app-ui` 2027 | **défauts C1 à C4** (corrigés, §2) ; filtres à mettre au contrat (§3) |

## 2. Défauts de l'Experience Layer, corrigés (CL-16)

| # | Constat | Correction |
| --- | --- | --- |
| C1 | Entraînement, « N séances guidées cette semaine » : toute séance arrêtée comptait, même **sans aucune série** (un abandon compté comme séance) | `ActivityOutcome.countFr` : seules les réalisées comptent ; les partielles sont dites à part (« 1 séance guidée réalisée cette semaine · 1 partielle ») ; un abandon n'est pas compté |
| C2 | « Dernières séances » : « Arrêtée » pour deux réalités (avec ou sans séries), mot différent du journal ; pastille terminée / pas terminée | « Réalisée », « Partiellement réalisée · 5 séries faites sur 14 », « Abandonnée · aucune série faite sur 12 » ; pastille pleine / à moitié / contour, l'état toujours écrit |
| C3 | Bilan d'une séance arrêtée : « seul le réalisé est compté » (avec ou sans séries ; ne dit pas que la séance ne compte pas) | « Séance partiellement réalisée : vos 2 séries faites comptent, la séance ne compte pas comme réalisée » ; « Séance abandonnée : aucune série faite, rien n'est compté ni à rattraper » ; « Séance réalisée » |
| C4 | Nom de la séance coupé par « … » dans « Dernières séances » (fait caché à 200 %) ; pastille centrée loin du nom | passe à la ligne ; pastille à hauteur de la première ligne |

`ActivityOutcome` (`experience-2027/…/journal/ActivityOutcomes.kt`) : présentation des 7 états, lue par **le nom**
de l'état — elle compile avec le modèle à 3 états d'aujourd'hui et avec celui de `525746d`, sans dupliquer
`ActivityFacts`. Mots identiques au journal (seul « prévue » remplace « planifiée », même sens).

## 3. Contrat de raccordement (Cursor, à l'intégration de `525746d`)

**Déjà prêts (Claude) — rien à changer** : `Today2027` (réalisées et partielles du jour, partielle dite, `corrected`
dit si l'hôte le passe), `ProgressUniverse` (« 3 activités réalisées · 1 partielle », jours actifs sur séries
réelles), `ProgressRhythm`, `LearningPath`, libellés de `Screens.kt` (historique) et `ProductActivityVisuals.kt` (« Activité
partiellement réalisée »). Ils lisent `ActivityOutcome.of(state.name)` : un `else -> "Annulée"` n'affichera plus
« Annulée » pour une partielle.

**À faire par Cursor** :

1. `Today2027` : passer `corrected = a.corrected` dans `DayActivity` (champ ajouté, défaut `false`).
2. Consommateurs hôte / anciens qui filtrent `COMPLETED` — choisir le prédicat d'`ActivityFacts`, pas un `==` :

   | Fichier (base Claude) | Usage | Prédicat |
   | --- | --- | --- |
   | `AppModel.kt:106` | entrée des moteurs | celui du moteur appelé (le lab a migré ses 14 consommateurs) |
   | `CapacitiesScreen.kt:39`, `ExerciseProgressScreen.kt:76` | séries, progression | `setsAreFacts` |
   | `SignatureV2.kt:172` | jours actifs | `setsAreFacts` |
   | `ProductHomeScreens.kt:29`, `:62` | « dernière activité » | `isObserved`, état dit si partielle |
   | `GlobalSearchHost.kt:61` | recherche d'activités | `isObserved` (+ abandons si l'historique complet est cherché) |
   | `AssistantScreen.kt:249`, `:880` | séances prévues | `isIntent` (PLANNED et PROPOSED) |

3. Reporter `ActivityOutcomes.kt`, les modifications de `TrainingHome.kt`, `TrainingReport.kt`, `TodayModel.kt`,
   `TodayComposer.kt`, `ProgressUniverse.kt`, `ProgressRhythm.kt`, `LearningPath.kt`, `TrainingHome2027.kt`,
   `Today2027.kt`, `Screens.kt`, `ProductActivityVisuals.kt`, et les tests (§5).
4. Après intégration : un test Robolectric avec une vraie `Activity` PARTIAL et une ABANDONED (impossible sur les
   bases actuelles à 3 états) — Aujourd'hui, Progrès, historique.

## 4. Constats pour Mistral Lab (non corrigés ici : ce n'est pas mon code)

| # | Où (lab `525746d`) | Constat | Gravité | Correction proposée |
| --- | --- | --- | --- | --- |
| M1 | `SportHistory.volume` (`sessions = rows.size`) sur `realizedActivities` (COMPLETED ∪ PARTIAL) | `totalsBySport.sessions`, `global.sessions`, `weeks[].sessions`, `comparePeriods` comptent une **partielle comme une séance** — contraire à la loi d'`ActivityFacts` (« compteur de séances = COMPLETED ») | majeur (statistique contradictoire avec le journal) | `sessions` = `rows.count(ActivityFacts::isCompleted)`, et un compte `partialSessions` à part |
| M2 | `JournalScenes.journal` en-tête | « N activités réalisées sur la période » repose sur M1 : une partielle y est dite réalisée | majeur | « N réalisées · M partielles » (même règle que `ActivityOutcome.countFr`) |
| M3 | `ActivityJournal2027.kt` | `ListRow(title=, supporting=, badge=)`, `EmptyState(phrase=)`, `SportIcons.history` : **n'existent pas dans le kit** ; l'écran ne compile pas | bloquant (intégration) | `ListRow("", titre, sous-titre, icon = …)` ; `EmptyState(icon, titre, phrase, action, onAction)` ; `SportIcons.Archive` |
| M4 | idem | `LazyColumn` dans `Page` (déjà défilante) : exception de mesure à l'exécution | bloquant | `forEach` dans la colonne de `Page` |
| M5 | idem | seul `stateFr` est montré (deux fois : sous-titre et « badge ») ; `row.badges` (« corrigée », « confirmé ») **n'apparaît pas** : une correction est invisible | majeur | sous-titre `date · résumé · état`, puis les badges ; « corrigée » toujours visible |
| M6 | idem | vide sans action réelle (D6 §7) | mineur | action « Enregistrer une activité » |

## 5. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `ActivityOutcomesTest` (5 : tous les états actuels présentés, mots du journal, sémantique d'`ActivityFacts`, séance guidée réalisée / partielle / abandonnée, compteurs qui ne fusionnent pas) | JVM | 5 / 5 |
| `TrainingEngineTest` (accueil : partielle dite et non comptée, abandon visible et non compté ; bilan partiel) | JVM | vert |
| `TodayComposerTest.aPartialSessionAndACorrectionAreSaidOnTodaysLine`, `ProgressUniverseTest.intentionsAndCancellationsAreNeverCountedAsDone` | JVM | verts ; `:experience-2027:test` 185 / 185 ; banc 368 / 368 |
| `JournalFidelity2027JourneyTest` (360 dp × 200 %, clair et sombre : trois états en mots, lecture TalkBack fusionnée, rien de coupé) | Robolectric SDK 34 | 1 / 1 |
| `Training2027JourneyTest` (bilan partiel) et non-régression `*2027*`, `*Today*` | Robolectric | 98 / 98 |
| Banc desktop `compose-check.sh journeys` | Compose desktop | 60 / 60 |
| Captures `training-recent-360-200`, `dark-…` (`ExperienceCaptures2027Test`, `CAPTURES_DIR`) | Robolectric | relues |
| Vraie `Activity` PARTIAL / ABANDONED dans l'application, TalkBack parlé, Galaxy | — | non exécuté (modèle à 7 états absent des bases Claude et Cursor) |
