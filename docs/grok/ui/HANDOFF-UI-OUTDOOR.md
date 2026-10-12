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

Les trois écrans ne modifient aucun hôte. Exception RV-06, demandée par la revue : `NativeMap` et le raccord `RoutePlanner` passent le diagnostic par `positionDiagnosticOffered`. `OutdoorMapHost` et `OfflineMapPanel` ne sont pas modifiés.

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

Audit du lot, après correction de la cible tactile du diagnostic (48 dp) et de cette fiche.

Exécuté, 0 échec :

- `experience-2027` et `app-ui`, filtres `com.programmesport.experience.outdoor.*` et `com.programmesport.adaptive.Outdoor*` : 147 tests.
- Détail : `OutdoorPlanningTest` 12, `OutdoorRouteTest` 9, `OutdoorConfidenceTest` 6, `OutdoorOutingTest` 4, `OutdoorPreparationTest` 3, `OutdoorReliefTest` 3, `OutdoorLocationControllerTest` 44, `OutdoorLocationUiTest` 24, `OutdoorMapLocationTest` 8 (SDK 34 et 36, Java 21), `OutdoorPlanning2027JourneyTest` 9, `OutdoorRoute2027JourneyTest` 13, `OutdoorPositionDiagnosticTest` 3, `OutdoorPositionDiagnosticGateTest` 1, plus les cinq autres classes Outdoor (7 tests).
- `compileDebugAndroidTestKotlin` : réussi. Les 10 tests instrumentés ne sont pas lancés : aucun appareil, aucune image d'émulateur.
- `tools/v2/quality/test_gate.py` : 28 tests, 4 ignorés, 0 échec.
- `compose-check.sh types` : TYPES OK, Compose desktop 1.7.3. Ce n'est pas une compilation Android.

## Limites

- Le mode compact de la carte n'affiche pas le bouton de diagnostic, même en mode développeur : le bloc de commandes est réservé au format large. Ce n'est pas une fuite.
- La distance totale d'un itinéraire n'est pas multipliée par le nombre de répétitions. L'hôte doit fournir la distance déjà comptée. Un test verrouille ce choix.
- R13 et R26 ne sont pas commencés. `GEO-S-01` n'a pas été retrouvé. Aucun APK, aucune fusion.
- Le banc `tools/v2` vient de Claude (RV-11). La branche Claude n'a pas été modifiée.

