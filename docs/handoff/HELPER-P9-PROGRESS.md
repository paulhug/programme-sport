# HELPER-P9-PROGRESS — Progrès « Période trop dense » (P9)

Branche : `helper/p9-progress`, issue de `origin/claude/sharp-knuth-ox64hf` @ `384978f84`.
Règles : code produit seulement, aucun test modifié, aucun fichier épinglé (`tools/v2/quality`, `HealthReading2027`), pas de schéma d'archive, données SYNTHETIC uniquement.

## État de base (384978f84)
`ProgressLongitudinalJourneyTest` : **1/5** (4 échecs)
- PASS `sportOnlyPeriodSaysItAndStaysComplete`
- FAIL `selectionSurvivesRestorationWithoutLosingContext` (ComposeTimeoutException 15 s)
- FAIL `periodChangeAndCorrectionUpdateTheFacts` (ComposeTimeoutException 15 s)
- FAIL `bodyProgressReadsJournalAndHealthTogetherAndOpensTheExactPoint` (AssertionError : dernier point = journal au lieu de Santé)
- FAIL `restAndActivityAreReadSideBySideWithSourcesAndHonestAbsences` (ComposeTimeoutException 15 s)

## Cause mesurée (trace temporaire, retirée)
Trace dans `HealthDashboardProjectionStore.read` sur `restAndActivity…` (identifiants tronqués, aucune valeur) :
`days=8 dayComplete=[true×8] amb=true` ; chaque nuit qui traverse minuit est publiée par ses deux jours civils
avec des vues **identiques** (même id, mêmes observations). Exemple : `8b69d1f4/obs=[8b69d1]/unres=1` ×2 et
`bc36aa5c/obs=[bc36aa]/unres=1` ×2 (nuit montre w-4 et nuit téléphone p-2, chevauchantes mais non rapprochées :
paire candidate non résolue).

**Le diagnostic transmis ne correspond pas à la mesure** : les deux vues d'une même nuit ne diffèrent pas
d'observations (l'identité d'un épisode ne contient que les records de séance, qui touchent les deux jours et sont
donc présents dans les deux `buildDay`). La simulation domain-model (`HealthEpisodes.build` par jour civil sur le
même jeu SYNTHETIC) donne exactement les mêmes vues.

Cause réelle : `HealthEpisodeViews.singleViews` n'accepte une vue recouvrante comme « déjà vue » que si
`unresolved` est vide des deux côtés. La **même** vue répétée par deux jours, portant une paire candidate non
résolue (w-4 ↔ p-2), est donc déclarée contradictoire → `ambiguous=true` → `complete=false` →
`HealthReading2027.universe` (épinglé) renvoie `limited=true` (« Période trop dense »).

## Correctif (`e2355b136`, `domain-model/.../HealthEpisodeViews.kt`, seul fichier produit modifié)
Dans `singleViews`, une vue **strictement répétée** (même id d'événement, mêmes observations, mêmes décisions
d'identité `grouped`/`unresolved`/`distinct`) est sautée sans lever `ambiguous`. La paire non résolue reste portée
par la vue conservée (les deux nuits w-4 et p-2 restent deux vues distinctes). Les chevauchements partiels, les vues
incluses non prouvées (paire non résolue ou décision « distinct ») et les id contradictoires restent ambigus,
comme l'exige `HealthEpisodeViewsTest`.

- Pas de changement de `HealthDashboardProjectionStore` ni de la préparation de projection : le contenu projeté
  persisté est inchangé, **donc aucune montée de `RULE` / `HealthDashboard.VERSION`**, aucune table, aucune
  migration, `SCHEMA_VERSION` inchangé.
- Aucun fichier épinglé, aucun test modifié.
- Le correctif proposé (construire l'épisode avec toutes ses observations quel que soit le jour) n'aurait pas
  suffi ici : les observations sont déjà identiques ; seule la règle « unresolved vide » rendait la copie ambiguë.
  Il reste pertinent pour une autre raison (résumé de sommeil par étapes calculé avec les seules étapes du jour),
  mais n'est pas exercé par ce test : non fait, à décider.

## Résultats
| Classe | Base `384978f84` | Après `e2355b136` |
|---|---|---|
| ProgressLongitudinalJourneyTest | 1/5 | **5/5** |
| HealthEpisodeViewsTest (domain-model) | — | 5/5 |
| HealthEpisodesTest, EventIdentityTest (domain-model) | — | 17/17, 15/15 |
| ProgressLongitudinalReceptionTest | — | 3/3 |
| HealthDense* (7 classes) | — | 20/20 (8/8, 4/4, 3/3, 2/2, 1/1 ×3) |
| HealthArchiveBackfillOwnershipTest | — | 10/10 |
| AssistantHealthEpisodeWindowTest (*HealthEpisode*) | — | 2/2 |
| HealthArchiveBackfillTest | **4/5** | 4/5 (même échec) |
| HealthPlatformStoreTest | **19/25** | 19/25 (mêmes 6 échecs) |

Les échecs de HealthPlatformStoreTest (5 × `Required value was null`/compteurs) et de HealthArchiveBackfillTest
(`expected PAUSED but was REVIEW`) sont **identiques sur la base** (worktree temporaire, supprimé) : préexistants,
sans lien avec ce correctif. Note : HealthPlatformStoreTest était 25/25 sur helper/health-dense ; il a régressé
sur `claude/sharp-knuth-ox64hf` entre-temps (hors périmètre P9).

`*HealthDashboard*` et `*HealthSleep*` ne correspondent à aucune classe du source set `test` d'app-ui
(HealthDashboardStoreTest est en samsungTest, HealthDashboardTest en engine-core) : non relancés faute de temps,
comme HealthLongHistoryRecipeTest (samsungTest), non concerné car le chargeur de projection n'a pas changé.

## Bilan
P9 corrigé : 4 tests rouges → verts, 0 régression mesurée.
Décisions ouvertes : (1) régression préexistante de HealthPlatformStoreTest 19/25 et HealthArchiveBackfillTest 4/5
sur la base ; (2) faut-il quand même construire les épisodes à cheval avec toutes leurs étapes (avec montée de RULE) ?
