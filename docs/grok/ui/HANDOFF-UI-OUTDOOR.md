# UI Outdoor — lot intégrable

Base produit : `cursor/android-convergence-2027` à `cd806d6f88b3f28b0d816fddffe40a2c115b91a6`.
Kit : `docs/design/` repris de `claude/youthful-faraday-jfif52` à `637c6d5525b2`. `docs/design-system/` n'existe pas.
Le banc `tools/v2` de cette base Cursor était en retard (RV-11). Il est recopié depuis la référence Claude, sans modifier la branche Cursor.

La PR #9 reste le premier brouillon, sur la mauvaise base et avec un fichier non prévu par le registre. Celle-ci la remplace pour l'intégration. Ne fusionnez ni l'une ni l'autre.

## Fichiers du registre

| Tâche | Fichier | Scène |
|---|---|---|
| R10 | `adaptive/PlaceSearch2027.kt` | `OutdoorPlanning.places` |
| R11 | `adaptive/LongRoutes2027.kt` | `OutdoorPlanning.route` |
| R12 | `adaptive/OfflineZones2027.kt` | `OutdoorPlanning.zones` |

Aucun hôte modifié : `OutdoorMapHost`, `NativeMap`, `RoutePlanner`, `OfflineMapPanel`.

## Raccord proposé à Cursor

- recherche d'un lieu : `PlaceSearch2027(scene, onChoose, onRetry)` ;
- itinéraire en plusieurs parties : `LongRoutes2027(scene, onMoveUp, onMoveDown)` ;
- fonds : `OfflineZones2027(scene, onOpen, onRetry)`.

L'hôte apporte les faits. L'écran ne géocode pas, ne trace pas et ne télécharge pas.

## Hors de ce lot

- R13 guidage : décision Claude D3, non commencé.
- R26 corpus : le registre le reporte tant que l'écran ne cite pas le catalogue filtré. Non commencé.
- Santé Work, Samsung Health, Health Connect : déjà dans la base Cursor. Non repris.
- RV-06 est corrigé dans `NativeMap` : le diagnostic passe par `positionDiagnosticOffered`.
- `GEO-S-01` est cité par le registre sur `0a588e9`, mais le texte n'a pas été retrouvé dans les dépôts. Aucun correctif inventé.

## Preuves

Exécuté : `OutdoorPlanningTest`, 12 tests JVM, 0 échec. `OutdoorPositionDiagnosticTest`, 3 tests JVM, 0 échec, dont la table de vérité du diagnostic.
Exécuté : `tools/v2/compose-check/compose-check.sh types` — TYPES OK, Compose desktop 1.7.3. Ce n'est pas une compilation Android.
Exécuté aussi : `OutdoorPlanning2027JourneyTest`, 4 tests Robolectric, SDK de compilation 37, écran 360 dp, police 200 %, 0 échec. Ce n'est pas un test instrumenté : aucun appareil n'était branché.
Non exécuté : `connectedAndroidTest`, émulateur, téléphone.
RV-06 est corrigé : le diagnostic n'apparaît que si `developerDiagnosticsEnabled` est vrai. Exécuté ensuite avec Java 21 : `OutdoorMapLocationTest` 8/8 (SDK 34 et 36), `OutdoorPositionDiagnosticGateTest` 1/1 et `OutdoorPlanning2027JourneyTest` 4/4. Tests instrumentés ajoutés, compilés (`compileDebugAndroidTestKotlin`, BUILD SUCCESSFUL) et non exécutés : aucun appareil ni émulateur. Fichiers : `OutdoorPlanning2027InstrumentedTest` (4 tests) et `OutdoorPositionDiagnosticInstrumentedTest` (1 test). Commande pour Cursor, sur une installation debug jetable : `./gradlew :app-ui:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.programmesport.adaptive.OutdoorPlanning2027InstrumentedTest,com.programmesport.adaptive.OutdoorPositionDiagnosticInstrumentedTest`.
Aucun P0 ou P1 Mistral Audit nouveau n'était publié. R26 et R13 ne sont pas commencés.
