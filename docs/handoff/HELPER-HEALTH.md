# HELPER-HEALTH — tests Robolectric Santé / Progrès longitudinal

- Branche : `helper/health-tests` (aucune PR)
- Base : `19886c40c` (origin/claude/sharp-knuth-ox64hf, « fix(planning): la confirmation d'un cours survit à la recréation de l'écran », 2026-11-14 20:14 Europe/Paris)
- Commande (une classe à la fois, jamais deux Gradle en parallèle) :
  `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Environnement : JDK Temurin 21 + Android SDK (`/workspace/android/env.sh`), `local.properties` local non versionné. 2 à 4 min par classe ; aucun OOM avec `-Xmx5g`.
  Les rapports XML sont effacés à chaque exécution Gradle : relancer une classe pour retrouver sa pile.
- Données : uniquement les jeux SYNTHETIC existants. Aucun fichier `src/main`, aucun stockage chiffré, schéma, sauvegarde, permission ou signature touché.

## Bilan par classe

| Classe | Résultat | Commit | Cause restante |
|---|---|---|---|
| HealthArchiveBackfillTest | 4/5 | — | P1 (import : PAUSED → REVIEW) |
| HealthBackfillV2PersistenceTest | 10/11 | — | P2 (confirmation d'un import partiel refusée) |
| HealthDenseContinuityTest | 2/8 | — | P3 (fenêtres denses plus refusées) |
| HealthDenseContinuityBenchmarkTest | 0/1 | — | P3 |
| HealthFactsReadingTest | 3/6 | — | P4 (lecture pas/poids bornée « limitée ») |
| HealthHistoryCatchUpJourneyTest | 3/4 | — | P5 (import manuel publié par famille, tâche qui survit à la REVIEW) |
| HealthMeasuresCaptureTest | 0/3 (navigation réparée) | `5ce3de02c` | P6 (pas bruts filtrés sur l'accueil Santé) |
| HealthPlatformReadCostTest | 0/1 | — | P7 (préparation de projection sur une page absente) |
| HealthCivilZoneHostTest | 0/1 | — | P8 (navigation perdue au changement de fuseau) |
| ProgressLongitudinalJourneyTest | 1/5 | — | P9 (Progrès : « Période trop dense » sur quelques mesures) |
| ProgressLongitudinalReceptionTest | 2/3 | — | P3 |

Une seule classe a reçu une adaptation de test légitime : HealthMeasuresCaptureTest. Depuis la page fréquence cardiaque, « Santé » revient d'abord à la page famille Cardio, puis à l'accueil, avec le titre vérifié par égalité stricte.
Toutes les autres pannes viennent de la logique d'import, de lecture ou de stockage. Conformément à la consigne, rien n'a été corrigé côté produit et aucune assertion n'a été affaiblie.

## Bugs produit (observé / attendu / commit suspect)

**P1 — HealthArchiveBackfillTest.interruptedPageResumesItsPersistedCursorInsteadOfRepeatingThePeriod** (l. 67)
- Observé : `expected PAUSED but was REVIEW`.
- Attendu : après une IOException transitoire sur la page 2, le run passe en PAUSED et reprend au curseur persisté.
- Cause : le wrapper `source()` de `HealthConnectDataImport` convertit l'IOException en `FamilyFailure(SOURCE_ERROR, stopImport=false)`. `HealthDataStore.failTask` règle alors la tâche, et le run passe en REVIEW sans curseur reprenable.
- Suspects : `cb8cad98f` (2026-11-07, isolate refused archive families), puis `8cd229a40` (2026-11-08, reprendre les imports Santé par famille).

**P2 — HealthBackfillV2PersistenceTest.aConfirmedPartialImportStillDoesNotClaimItsWholePeriod** (l. 112/125)
- Observé : `IllegalStateException: HEALTH_IMPORT_NO_COMPLETE_FAMILY` lors de `confirm(run, true)`.
- Contexte : run `hcExpected` avec une tâche WeightRecord complète et une tâche en échec de validation.
- Attendu : la confirmation passe en CONFIRMED (partial) sans revendiquer la couverture de la période.
- Cause : `HealthDataStore.apply` ne retient comme éligibles que les familles dont toutes les tâches sont complètes. Une famille partiellement échouée ne peut donc plus être confirmée.
- Suspect : `8cd229a40` (introduit `hcEligibleTypes.isEmpty()` → check).

**P3 — Fenêtres denses plus refusées en bloc**
- Tests concernés :
  - HealthDenseContinuityTest : 6 tests, l. 147/168/192/213/235/270, par exemple « la fenêtre dense doit être refusée en bloc ».
  - HealthDenseContinuityBenchmarkTest.denseFamilyDoorsAndReturnMeasured : l. 248, « un import force une re-tentative réelle ».
  - ProgressLongitudinalReceptionTest.aRefusedDenseBodyPeriodMustSayLimitedRatherThanNoMeasuresReceived : l. 85, « fixture must actually trigger the existing bounded reader ».
- Observé : `readDashboard(...)` renvoie `limited=false`, ou ne redécode rien, sur 2001 enregistrements SYNTHETIC.
- Attendu : refus borné, ré-tentative réelle après un nouvel import.
- Cause probable : la lecture passe désormais par la projection quotidienne persistée. Si la projection est incomplète, `ed0ccf21c` bascule sur une lecture directe au lieu d'un refus dense.
- Suspects : `ca01d0da6` (2026-11-08, persist committed daily dashboard projections), `5d325c12e` et `ed0ccf21c` (2026-11-14, « une projection incomplète n'est plus présentée comme une période trop dense »).

**P4 — HealthFactsReadingTest**
- Tests et observations :
  - `nineDaysTwoProducersSleepWeightStepsStayExact` : l. 121, `assertFalse(stepsRead.limited)` échoue.
  - `excludedWeightStaysVisibleAndNeverLatest` : l. 205, NPE sur `.data!!`.
  - `overlappingSameProducerStepsInvalidateDayTotalHonestly` : l. 228, NPE sur `.data!!`.
- Observé : `HealthFacts.steps/weight` renvoient une lecture « limitée » (`data=null`) sur 9 jours SYNTHETIC.
- Attendu : séries exactes par producteur.
- Suspects : `ca01d0da6`/`5d325c12e` (lecture par projection). Les correctifs partiels `ed0ccf21c` et `33f1650af` (2026-11-14) ne suffisent pas.

**P5 — HealthHistoryCatchUpJourneyTest.manualPreparationNeverReplaysTheOldAutomaticChoiceOrActiveTicket**
- Observé : résultat instable.
  - Soit `IllegalStateException: attempt to re-open an already-closed object` : `HealthConnectDurableImport.change` → `compareManualImportTicket` (HealthConnectDurableImport.kt:109/379) écrit après la fermeture de la base de test.
  - Soit le run n'est jamais observé en REVIEW : l'écran affiche « À jour ».
- Attendu : deux familles lues, run en REVIEW non confirmé.
- Cause : l'import durable continue après la REVIEW et publie chaque famille complète via `confirmHealthConnectFamily` (HealthConnectDataImport.kt:310). La REVIEW n'est donc qu'un état transitoire.
- Une attente supplémentaire côté test a été essayée puis retirée : elle ne fait que révéler l'auto-publication.
- Suspect : `8cd229a40` (publication par famille).
- Décision produit à prendre : un import manuel doit-il encore attendre une confirmation ?

**P6 — HealthMeasuresCaptureTest** : les 3 tests, étape `health-line-steps`.
- Observé : l'accueil Santé affiche « Pas : Non reçu ». Il n'y a ni ligne pas ni section pas dans Activité.
- Attendu : le fixture SYNTHETIC `HealthMixedArchiveFixture` contient des StepsRecord du 17 au 30 sept. 2026, mais aucun total quotidien Health Connect ; les pas bruts devraient s'afficher.
- Cause : `HealthConnectDailyPresentation.rawCumulative` filtre les pas, distances et énergies brutes au profit des « Totaux Health Connect » (HealthReading2027.kt ~l. 152/485).
- Suspect : `6ea69ab38` (2026-11-08, remplacer les totaux Health Connect). `33f1650af` n'a rétabli le repli « pas bruts » que dans `HealthFactsReading`, pas dans `HealthReading2027`/accueil.
- Solution possible : soit le produit rétablit ce repli, soit le fixture (hors périmètre autorisé) ajoute des totaux SYNTHETIC.

**P7 — HealthPlatformReadCostTest.latestFromExistingIndexedRecentWindowNeedsNoNewDurableIndex**
- Observé : `CursorIndexOutOfBoundsException: Index 0 requested, with a size of 0`.
- Pile : `HealthDataStore.prepareDashboardProjection` → `load` (HealthDataStore.kt:41, `SELECT byteCount,digest FROM pages` sans ligne) ← `HealthDashboardProjectionStore.backfill` ← `readDashboard` (HealthDashboardReading.kt:63).
- Contexte : le fixture insère `revisions`/`heads`/`browse_records`/`browse_pages` sans ligne `pages`, comme une archive « déjà indexée ».
- Attendu : la lecture « dernière mesure » s'appuie sur l'index existant, sans nouvel index durable.
- Cause : la préparation de projection exige désormais la page source.
- Suspects : `ca01d0da6` puis `cd9cf69ef` (2026-11-08). Le test n'a pas été modifié : cela reviendrait à toucher la forme du stockage.

**P8 — HealthCivilZoneHostTest.aDeviceZoneChangeRemountsCapturedReadsAndPreservesTheSelectedMetricAndCivilDate** (l. 53)
- Observé : `health-navigation` = `home:2026-11-12` après le changement de fuseau.
- Attendu : `synthetic-metric-id:2026-11-10`. Le remontage (mounts=2, zone capturée) fonctionne.
- Cause probable : dans `HealthCivilZoneHost`, `key(mountedZone)` enveloppe `SaveableStateProvider("health-navigation")`. La clé du groupe entre dans le `currentCompositeKeyHash` des `rememberSaveable` internes, donc l'état sauvegardé sous l'ancien hash n'est jamais relu.
- Piste : remonter le remontage à l'intérieur du provider, ou ne pas faire varier la clé du groupe parent.
- Suspect : `36b07d50c` (2026-11-14, « la navigation Santé survit au changement de fuseau »). Le correctif et le test arrivent ensemble, et le test est rouge.

**P9 — ProgressLongitudinalJourneyTest** (4 tests) — cause exacte établie par Claude le 15/11 (traces) :
- `HealthDashboardProjectionStore.read` renvoie 8 jours, TOUS complets, mais `complete=false` parce que `eventViews.ambiguous=true`.
- Une nuit de sommeil qui traverse minuit est projetée dans les deux jours civils. Chaque jour la construit avec ses propres observations (`HealthEpisodes.build` par jour) : les deux vues partagent l'ancre de séance sans que l'une contienne l'autre, et `HealthEpisodeViews.singleViews` les déclare donc contradictoires.
- Correctif à faire hors fichier épinglé : construire l'épisode d'une nuit avec toutes ses observations (quel que soit le jour de stockage), ou fusionner à la lecture les vues d'un même id dont les observations sont compatibles, avant `singleViews`.
- Ancien diagnostic conservé ci-dessous.
- Observé : avec 7 nuits et 4 mesures SYNTHETIC, Repos affiche « Période trop dense / Trop de nuits à lire d'un coup ». L'évolution corporelle affiche « Période trop dense » et ne lit que le journal (dernier point `8 nov. 2026 : 82,9 kg · import · Samsung Health` au lieu de 81,6 kg import Santé). Les attentes de 15 s expirent.
- Attendu : nuits fusionnées/comptées, mesures Santé lues avec le journal.
- Cause : `HealthReading2027.universe` (l. 127-130) renvoie `limited=true` dès que la projection est absente ou incomplète. `ed0ccf21c` n'a corrigé que `readDashboard`/`HealthFacts`.
- Suspects : `5d325c12e` (2026-11-08, render persisted known views) et `8cd229a40` (ajout `!known.complete && prepareMissing`).

## Remarque
Plusieurs pannes (P3, P4, P6, P7, P9) ont la même racine : la lecture par projection quotidienne persistée, introduite le 2026-11-08, et ses replis incomplets.
Un correctif produit unique (repli borné cohérent dans `HealthReading2027.universe` et l'accueil Santé, plus le refus dense) devrait en débloquer la majorité.
