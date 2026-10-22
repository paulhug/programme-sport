# Preuves — hôte des budgets hebdomadaires déclarés

- Branche `planning1/weekly-budgets-host-20261019`, HEAD de code `f057e2888699319cdfe483b3c40cb3e28f5df7a5`.
- Base : PR #116 `0e74edc70e6fc5215122efa921f520ec0e3ae97c`, elle-même sur #106 `82461af4`.
- Données synthétiques. JDK 21, toolchain JDK 17, SDK Android 37 (`platforms;android-37.0`), `--dependency-verification=strict`.
- Room du test de persistance : Robolectric API 34, SQLite du framework. Pas SQLCipher, pas d'appareil.

## Suites ciblées (avant la comparaison de module)

| Suite | Tests | Échecs |
|---|---|---|
| `WeeklyBudgetsHostTest` | 7 | 0 |
| `WeeklyBudgetsBindingTest` | 2 | 0 |
| `WeeklyBudgetsPersistenceTest` | 2 | 0 |

## Modules concernés, même commande

`./gradlew --dependency-verification=strict :domain-model:test :engine-core:test :data-local:testDebugUnitTest :app-ui:testDebugUnitTest --continue`

Comparaison au relevé de `0e74edc7` (`docs/evidence/grokbot2-android-port-sportplanner-29-31-33/suites-branche.txt`).

| Module | 0e74edc7 | Ce lot |
|---|---|---|
| domain-model | 9 classes, 96 tests, 0 échec | 9 classes, 96 tests, 0 échec |
| engine-core | 165 classes, 1481 tests, 0 échec | 166 classes, 1488 tests, 0 échec |
| data-local | 3 classes, 36 tests, 0 échec | 3 classes, 36 tests, 0 échec |
| app-ui | 250 classes, 1210 tests, 10 échecs | 252 classes, 1214 tests, 11 échecs |

L'écart de volume est celui des tests ajoutés : +7 engine-core, +4 app-ui. domain-model et data-local sont inchangés.

Les 10 échecs déjà nommés sur `0e74edc7` sont les mêmes, dont `SessionChangeGuardSheetTest` (`ComposeTimeoutException` 10 s) et `PlanningCivilCorrectionJourneyTest` (nœud Compose sans action de défilement). Aucun des deux n'asserte un budget.

Un onzième échec apparaît seulement dans cette suite globale : `ExerciseIllustration2027JourneyTest.newlyAdmittedPullupGuideIsAccessible` (`TestTag = m3d-canvas` absent). Relancé seul juste après : vert (1 exécution). Le test ouvre une fiche d'exercice ; il n'appelle ni `WeeklyBudgets`, ni `SportPlanner`, ni `Settings`. Ce n'est pas une preuve statistique d'instabilité.

## Non exécuté

Modules hors périmètre (anatomy, experience, connectors, visuels, etc.), tests instrumentés, SQLCipher JNI, CI, APK. La fusion avec #112 n'a pas été compilée : `merge-tree` seulement.
