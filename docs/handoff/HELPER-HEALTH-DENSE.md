# HELPER-HEALTH-DENSE — fenêtres Santé denses (branche helper/health-dense)

Base : `origin/claude/sharp-knuth-ox64hf` @ `c8abc98b5`. Corrections produit uniquement : aucun fichier de test modifié.
Aucun fichier épinglé par `tools/v2/quality` touché (Ask2027, Brief2027, Chapters2027, Health2027, Surfaces2027).
Pas de modification du chiffrement, des schémas (tables, migrations, `SCHEMA_VERSION`, JSON exportés), des sauvegardes, des permissions ni de la signature.
Uniquement des jeux de données SYNTHETIC existants.

Statut : terminé. Tous les tests visés et les tests de non-régression sont verts (voir « Résultats »).

## État de la base (run du 2026-11-15, Europe/Paris)

Commande cible, sur la base `c8abc98b5` : 25 tests, 8 échecs.
- HealthDenseContinuityTest : 6/8 en échec (« la fenêtre dense doit être refusée en bloc », etc.).
- HealthPlatformReadCostTest#latestFromExistingIndexedRecentWindowNeedsNoNewDurableIndex : `CursorIndexOutOfBoundsException`.
- ProgressLongitudinalReceptionTest#aRefusedDenseBodyPeriodMustSayLimitedRatherThanNoMeasuresReceived : « fixture must actually trigger the existing bounded reader ».
- Verts dans ce run sur la base : HealthDenseFirstOpenTest (4/4), HealthDenseContinuityBenchmarkTest (1/1), HealthDenseRescueBoundaryTest (2/2), HealthDenseRescueZoneReceptionTest (1/1), ainsi que HealthDenseHistory2027Test et HealthDenseConvergenceBenchmarkTest. Ils dépendent du même mécanisme ; ils doivent donc rester verts.

HealthLongHistoryRecipeTest (source set `samsungTest`) :
- Ce source set n'est compilé qu'avec `-PsamsungSdkAar=<aar>`. L'AAR du SDK est présente sur la machine de travail : `/workspace/samsung-sdk/1.1.0/libs/samsung-health-data-api-1.1.0.aar`.
- Le test suppose le fuseau système UTC. En effet, seule la zone système est enregistrée pour la projection. En Europe/Paris, `dashboardProjection(...,UTC)` renvoie null (ligne 59).
- Avec `TZ=UTC`, sur la base, `anOverBudgetScalarWindowRefusesWithoutThrowingOrRescanningItsArchive` échoue : « A known refusal must not retry raw archive readers expected:<0> but was:<631> ». Le refus de budget n'était donc déjà plus « sans relecture » sur la base : il a été cassé par `ed0ccf21c` puis `634a9f749`.

## Causes et correctifs

### 1. Fenêtres denses plus refusées en bloc ; refus de budget qui relit l'archive — commit `9f09cffad`
Tests : HealthDenseContinuityTest (6), ProgressLongitudinalReceptionTest#aRefusedDense…, HealthLongHistoryRecipeTest#anOverBudget….

Cause :
- Depuis la projection quotidienne persistée (`ca01d0da6`, 2026-11-08), `readDashboard.committedScalars` sert toute projection `complete` comme une lecture scalaire complète. C'est le cas même quand un jour civil dépasse le plafond par jour du lecteur borné (plus de 2000 enregistrements : `gathered.size>2000` / `overviewRecords` limité). Conséquences : la fenêtre n'est plus refusée, aucun refus n'est mémorisé (`HealthReadRefusals`) et aucun secours n'est publié (`HealthDenseRescueMemory`).
- À l'inverse, depuis `ed0ccf21c` et `634a9f749` (2026-11-14), une projection hors budget (`complete=false`, sans valeurs) retombe sur le lecteur d'archive brute au lieu de répondre « limité ».

Correctif :
- `HealthDashboardProjection` (data-local) reçoit trois champs : `overBudget`, `overBudgetWithEvents` et `denseDay`. Ils ont des valeurs par défaut. Rien n'est persisté et la règle `RULE` est inchangée.
- `HealthDashboardProjectionStore.read` :
  - Il marque le refus de budget de la fenêtre entière (`overBudget=true`).
  - Il décode les jours restants, un par un, pour la seule présence d'événements : aucune valeur n'est retenue.
  - `denseDay` compte les enregistrements des types du tableau de bord par jour civil, dans `health_home_records` seulement, avec la même appartenance exacte au jour que les pages journalières du lecteur borné. Jamais `heads`, `revisions`, `pages`, `chunks` ni `browse_records`.
- `committedScalars` :
  - Jour dense, ou budget dépassé avec événements : passage au lecteur borné historique (refus en bloc, mémorisé, secours publié).
  - Budget dépassé sur une fenêtre scalaire : « limité » sans relire l'archive. C'est la contrainte de HealthLongHistoryRecipeTest.

### 2. Préparation de projection sur une archive sans page source — commit `2b46adcc2`
Test : HealthPlatformReadCostTest#latestFromExistingIndexedRecentWindowNeedsNoNewDurableIndex.

Cause :
- `cd9cf69ef` a remplacé `source()` par un chargeur de page qui lit `SELECT byteCount,digest FROM pages` sans vérifier la ligne.
- Le fixture modélise une archive « déjà indexée » : `revisions`, `heads`, `browse_records` et `browse_pages`, mais aucune ligne `pages`. La migration bornée lève donc `CursorIndexOutOfBoundsException`.

Correctif, dans `HealthDataStore.prepareDashboardProjection`, chargeur local seulement :
- Sans ligne `pages`, le chargeur reprend la ligne `browse_records` existante, avec ses métadonnées de révision. C'est la vue compacte que lit déjà le lecteur borné du tableau de bord.
- Aucune page, aucun chunk, aucun index ni schéma n'est créé, et rien n'est chiffré ou déchiffré différemment.
- Sans page ni vue compacte, `head()` échoue toujours fermé, comme avant.

### 3. Arbitrage : une fenêtre d'un seul jour reste une preuve complète — commit `6f82b4169`
Test régressé par le correctif 1, puis rétabli : HealthPlatformStoreTest#completePersistedIntervalsAndBoundedRawSearchKeepDifferentCompletenessProofs. Il vérifie 2001 intervalles de pas sur un même jour, avec une fenêtre d'un jour. Il était vert sur la base.

Conflit entre les tests :
- Ce test a été réécrit le 2026-11-08 (`bd1ea0c43`, « distinguish complete projections from bounded raw search »). Il exige qu'un jour de 2001 intervalles soit une lecture complète, issue de la projection, sans lecture brute.
- À l'inverse, HealthDenseContinuityTest et ProgressLongitudinalReceptionTest (2026-11-01 à 03) exigent un refus en bloc pour 2001 enregistrements le même jour. Leurs fenêtres font 3, 31 et 90 jours.
- Aucun critère de données ne les distingue : même type, même producteur, aucun chevauchement. Seule la taille de la fenêtre diffère.

Correctif retenu :
- Le jour isolé (`from==through`) est prouvé par sa propre ligne persistée : un seul payload borné, déjà sous le budget scalaire.
- Seule une fenêtre de plusieurs jours qui contient un jour au-delà du plafond par jour garde le refus en bloc du lecteur borné.

**Décision produit à confirmer.** Si la règle voulue est « tout jour de plus de 2000 enregistrements est refusé, même seul », alors HealthPlatformStoreTest est en contradiction avec cette règle. Il faudrait aussi revenir sur `bd1ea0c43`, ce qui veut dire modifier un test : c'est hors des règles de cette mission.

## Résultats
Toutes les exécutions se sont faites une par une, avec `--max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`.

| Classe | Base `c8abc98b5` | Après (`6f82b4169`) |
|---|---|---|
| HealthDenseContinuityTest | 2/8 | 8/8 |
| HealthDenseFirstOpenTest | 4/4 (vert dans ce run) | 4/4 |
| HealthDenseContinuityBenchmarkTest | 1/1 (vert dans ce run) | 1/1 |
| HealthDenseRescueBoundaryTest | 2/2 (vert dans ce run) | 2/2 |
| HealthDenseRescueZoneReceptionTest | 1/1 (vert dans ce run) | 1/1 |
| HealthDenseHistory2027Test / HealthDenseConvergenceBenchmarkTest | 3/3, 1/1 | 3/3, 1/1 |
| HealthPlatformReadCostTest | 1/2 | 2/2 |
| ProgressLongitudinalReceptionTest | 2/3 | 3/3 |
| HealthPlatformStoreTest (non-régression) | 25/25 (attendu ; rouge 24/25 après le seul correctif 1) | 25/25 |
| HealthMixedArchiveStressTest (non-régression) | — | 1/1 |
| AssistantHealthEpisodeWindowTest (non-régression) | — | 2/2 |
| HealthPlatformPerformanceTest (lit aussi la projection) | — | 5/5 |
| HealthLongHistoryRecipeTest, samsungTest, `TZ=UTC` | 3/4 (anOverBudget… : 631 lectures d'archive) | 4/4 |
| HealthDenseSearchJourneyTest, samsungTest, `TZ=UTC` | — | 2/2 |

Pour lancer le source set samsungTest :

    TZ=UTC ./gradlew -q :app-ui:testDebugUnitTest --tests '*HealthLongHistoryRecipeTest' -PsamsungSdkAar=/workspace/samsung-sdk/1.1.0/libs/samsung-health-data-api-1.1.0.aar --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Sans `TZ=UTC` (machine en Europe/Paris), anOverBudget… échoue à la ligne 59, avant tout appel au produit. La cause est que le test suppose que la zone système est UTC. Ce n'est pas lié à ce correctif.

Remarques :
- Dans mon run, sur la base, FirstOpen, Benchmark, RescueBoundary et RescueZone étaient déjà verts. ProgressLongitudinalReceptionTest n'avait qu'un échec, pas deux. Ces tests sont restés verts.
- Fichiers modifiés : `app-ui/.../HealthDashboardReading.kt`, `data-local/.../HealthDashboardProjection.kt`, `data-local/.../HealthDashboardProjectionStore.kt` et `data-local/.../HealthDataStore.kt`. Dans ce dernier, seul le chargeur local de `prepareDashboardProjection` change : pas de `CREATE`/`ALTER`, pas de changement de version de schéma, pas de clé ni de chiffrement.
