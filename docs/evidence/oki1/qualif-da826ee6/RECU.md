# Reçu — qualification de l'assemblage Codex, 19 octobre 2026

Décision : **reçu avec réserves**.

SHA publié à la clôture : `da826ee66ad4e6f1a02279953cd40e0de3476f1b` (2026-10-19 17:51:03 +0200). Relevé final `2026-10-19T18:00:54+02:00`, distant toujours ce SHA. Chaque chiffre ci-dessous est celui du SHA exécuté. Les résultats de `6a7994da`, des donneurs et de #137 ne qualifient pas cet arbre.

`adb devices -l` à `2026-10-19T17:58:45+02:00` : liste vide. Aucune instrumentation. Aucun Galaxy.

## Mouvement de #112 pendant la qualification

| SHA | Heure du commit | Nature |
| --- | --- | --- |
| `6a7994da1dc42ec4eac0ba2610212182fd4dee96` | 2026-10-19 17:20:45 +0200 | HEAD au départ |
| `4ee668772baaa912994ce837459d9a64b39fc046` | 2026-10-19 17:41:16 +0200 | Code batteries : concurrence, Programmes/Progrès, attente du rendu, tombe du lien |
| `8583f11a18609c62dce69f14febba68eb026d5d1` | 2026-10-19 17:42:36 +0200 | Workflow de qualification et note. Aucun Kotlin |
| `da826ee66ad4e6f1a02279953cd40e0de3476f1b` | 2026-10-19 17:51:03 +0200 | HANDOFF, contrat, preuve, deux outils Python. Aucun Kotlin depuis `8583f11a` |

HANDOFF au SHA final : réception sélective de #132, #134, #135, #136, #131, #130, #133 et du raccord des scènes batteries. Il annonce 16 tests batteries nouveaux non exécutés au moment de la publication. Ils ont été exécutés ici, sur les SHA indiqués.

## Compilation

Modules : `:domain-model:compileKotlin`, `:engine-core:compileKotlin`, `:engine-core:compileTestKotlin`, `:experience-2027:compileKotlin`, `:experience-2027:compileTestKotlin`, `:data-local:compileDebugKotlin`, `:connectors:compileDebugKotlin`, `:connectors:compileDebugUnitTestKotlin`, `:app-ui:compileDebugKotlin`, `:app-ui:compileDebugUnitTestKotlin`. Vérification stricte des dépendances, sans daemon. JDK 17. Aucun APK.

| SHA exécuté | Fenêtre | Code | Tâches |
| --- | --- | --- | --- |
| `4ee66877` | `2026-10-19T17:42:25+02:00` → `2026-10-19T15:44:38+00:00` | 0 | 80 exécutées, 2 min 11 s. Le distant est passé à `8583f11a` pendant la campagne |
| `8583f11a` | `2026-10-19T17:45:56+02:00` → `2026-10-19T15:48:10+00:00` | 0 | 80 exécutées, 2 min 13 s |
| `da826ee6` | `2026-10-19T17:59:09+02:00` → `2026-10-19T15:59:17+00:00` | 0 | 80 à jour, 8 s. Même commande, sources Kotlin identiques à `8583f11a` |

`:app-ui:compileDebugKotlin` est dans ces trois campagnes. L'échec de compilation de `6309bdf7` ne se transfère pas ; il n'est pas reproduit sur ces SHA.

## Identité des correctifs reçus

Blobs sur `da826ee6`, identiques aux PR d'origine, et aucun diff Kotlin de ces fichiers depuis `6a7994da` :

| Correctif | Fichier | Blob |
| --- | --- | --- |
| #132 | `PlanningUndoReceiptJourneyTest.kt` | `f28c8c3a0cd6c730db7d0ff60d33529324c578d6` |
| #135 | `SportPlannerGoalAttributionTest.kt` | `4ba9aaba9c054000dc2f09a59fc4a2cf9524659f` |
| #135 | `sportplanner-decisions-d22c283a.txt` | `5d6fb61d17c998c1732f9332a6395ee301043d50` |
| #134 | `SessionSwitchBinding.kt` | `e450e8e3a9fd9f60cd95386c2a3a407734930ecf` |
| #134 | `Today2027.kt` | `9c103fb138734b8e12e0eeca5cf0f5e2e5660cee` |
| #136 | `OutdoorNotificationServiceTest.kt` | `18d98ddbe2345c91ed94ca8693806fd5bf946a3b` |

#136 : le fichier de test est celui de `bd2a69c5`, attente du looper comprise. Les assertions n'ont pas été réduites. Codex a ajouté `tools/beta-convergence/probes/NotificationOrderProbe.java` (19 lignes). Cette sonde n'a pas été exécutée ici. `MainActivity.kt` reste le fichier de #134 plus le retour batteries ajouté par Codex sur `6a7994da` (+25/−1 par rapport à `5d2e6b94`) ; ce fichier ne change plus jusqu'à `da826ee6`.

## Tableau — SHA exécuté pour la décision

Robolectric : `:app-ui:testDebugUnitTest`, `SPORT_TEST_JAVA_HOME` JDK 21. JVM : tâches `test` / `testDebugUnitTest` indiquées dans `command.txt`. Fuseau écrit dans `tz.txt` de chaque dossier.

| Lot | Garantie visée | Campagne | Vert / rouge |
| --- | --- | --- | --- |
| #132 | Annulation Planning, trois fuseaux | `8583f11a` Robolectric UTC, XML `2026-10-19T15:50:32.700Z` | 3 / 0 |
| #132 | Paris | `da826ee6` Robolectric, XML `2026-10-19T15:53:45.173Z`, code 0, fenêtre `17:52:07+02:00` → `17:53:52+02:00` | 3 / 0 |
| #132 | New York | `da826ee6` Robolectric, XML `2026-10-19T15:54:55.590Z`, code 0, fenêtre `17:54:36+02:00` → `11:55:02-04:00` | 3 / 0 |
| #134 | `SessionChangeGuardTest` | `8583f11a` Robolectric UTC, XML `2026-10-19T15:50:35.552Z` | 15 / 0 |
| #134 | `SessionSwitchTypedHostTest` | même campagne, XML `2026-10-19T15:50:35.780Z` | 4 / 0 |
| #134 | `SessionSwitchTypedJourneyTest` | même campagne, XML `2026-10-19T15:50:35.889Z` | 2 / 0 |
| #135 | Attribution | `8583f11a` JVM UTC, XML `2026-10-19T15:49:00.744Z`, campagne code 0, `17:48:52+02:00` → `15:49:02+00:00` | 4 / 0 |
| #136 | Notification, trois exécutions | `8583f11a` UTC XML `2026-10-19T15:50:23.719Z` ; `da826ee6` Paris XML `2026-10-19T15:53:34.427Z` ; `da826ee6` New York XML `2026-10-19T15:54:44.729Z` | 6 / 0 à chaque fois |
| #131 | Cohérence Coach / Planning | `8583f11a` JVM, XML `2026-10-19T15:49:00.240Z` | 8 / 0 |
| #130 | Garde Trail | `MountainRouteLimitTest` 4 / 0 XML `15:49:00.637Z` ; `RouteVariantSearchTest` 6 / 0 XML `15:49:00.726Z` ; `RouteVariantTransportTest` 6 / 0 XML `15:49:02.132Z` | verts |
| #133 | Moteur typé, fuseau civil | `AssessmentBatteryTypedCausesTest` 10 / 0 XML `15:49:00.120Z`, dont `eligibleInstantChangesCivilDateWhenTheZoneChanges` | vert |
| #133 voisin | `AssessmentBatteryTest` | XML `2026-10-19T15:48:59.881Z` | 12 / 0 |
| 16 tests batteries | Journal, parcours canonique, hôte | voir ci-dessous | un rouge |

Campagne Robolectric UTC de `8583f11a` : `2026-10-19T17:50:06+02:00` → `2026-10-19T15:50:42+00:00`, code 1, 44 tests, 1 échec. Le distant est passé à `da826ee6` pendant cette campagne. Aucun Kotlin n'a divergé ensuite. Cette campagne n'a pas été rejouée en entier sur `da826ee6`.

### Les 16 tests batteries et le voisin d'écran

Sur `8583f11a` :

| Classe | Tests | Échecs | XML |
| --- | --- | --- | --- |
| `BatteryJournalBindingTest` | 5 | 0 | `2026-10-19T15:49:01.372Z` |
| `BatteryCanonicalJourneyTest` | 7 | 0 | `2026-10-19T15:50:15.710Z` |
| `BatteryRealHostJourneyTest` | 4 | 1 | `2026-10-19T15:50:19.434Z` |
| `SportConvergenceJourneyTest` | 3 | 0 | `2026-10-19T15:50:36.322Z` |

`unfinishedAndDeletedScoresNeverBecomeZeroOrSuccess` passe. La tombe ajoutée par Codex (payload `"null"`, `deleted = true`) satisfait `referenceIssues` : une entrée supprimée n'est pas décodée par `Journal.validate`. `anAssociationMadeDuringTheEffortCannotEraseItsLaterMeasuredResult` est dans les 7 verts du parcours canonique. `realProgrammesCardKeepsTheChosenBatteryAndReturnsToProgrammes` est dans les méthodes vertes de l'hôte. L'unique échec de la classe est `claudeComposerCreatesOnlyTheExplicitBatteryAndNoScore`.

`SportConvergenceJourneyTest` passe après l'attente de `battery-card-fixture-battery` introduite à `4ee66877`. Sur `6a7994da` la même méthode était rouge parce que le prédicat observait le journal pendant « Lecture des batteries… ».

## Défaut reproductible

`BatteryRealHostJourneyTest` ligne 55, SHA exécuté `8583f11a`. `performScrollTo` sur `battery-form-name-error` : l'arbre fusionné ne contient aucun nœud, l'arbre non fusionné en contient un. Le libellé est le `supportingText` du champ (`Battery2027.kt`). L'assertion « aucune batterie » n'est pas atteinte sur l'assemblage.

Correctif de test seul, branche `oki1/fix-batterie-erreur-nom-visible`, commit `ccb76248952fb52ac08b5434177ea1ac533fa81b`, PR brouillon #142, base #112. `useUnmergedTree = true`. Assertions inchangées.

Réexécution Robolectric UTC sur `ccb76248` : fenêtre `2026-10-19T17:55:46+02:00` → `2026-10-19T15:58:00+00:00`, code 0, XML `2026-10-19T15:57:52.195Z`, 4 tests, 0 échec, dont la méthode qui échouait. Le distant était `da826ee6`.

## Campagnes de `6a7994da`, non transférées

HEAD au départ, puis dépassé. Compilation stricte code 0, `2026-10-19T15:26:19+00:00` → `15:28:34+00:00`, 80 tâches, 2 min 14 s. JVM UTC code 1 : le lien sans tombe échoue (`IllegalArgumentException` dans `fromCurrent`, XML `15:29:08.649Z`, 5 tests, 1 échec) ; les autres classes de cette campagne sont vertes (attribution 4, cohérence 8, Trail 4, recherche 6, transport 6, causes typées 10, `AssessmentBatteryTest` 12). Robolectric UTC code 1, 42 tests, 2 échecs : l'erreur de nom, et `SportConvergenceJourneyTest` (XML `15:31:17.598Z` et `15:31:34.203Z`). #132 UTC 3 / 0, Paris 3 / 0, New York 3 / 0. #136 : 6 / 0 en UTC, Paris et New York. Ces chiffres restent attachés à `6a7994da`.

#139 (`3b55725e`) rend le fixture de tombe vert sur le parent `6a7994da` : JVM 5 / 0, XML `2026-10-19T15:40:31.125Z`. L'assemblage suivant a son propre fixture, vert sur `8583f11a`. #140 et #141 visaient `6a7994da` ; le diff à recevoir pour l'erreur de nom est #142.

## Hors périmètre exécuté

Instrumentation : non lancée. Galaxy : non lancé. Suite Robolectric complète de `:app-ui` : non lancée. Sonde `NotificationOrderProbe` : non lancée. Variante Samsung et AAR : non modifiés, non désactivés.

## Décision

L'assemblage `da826ee6` compile, les correctifs #132, #134, #135 et #136 sont intégraux et verts sur les SHA exécutés, ainsi que #130, #131, #133 et 15 des 16 tests batteries annoncés. Le seizième est rouge pour un finder d'arbre fusionné ; le libellé d'erreur est composé ; #142 le rend vert sans assouplir l'assertion et n'est pas encore dans l'assemblage. Pas de mesure instrumentée ni Galaxy. Reçu avec ces réserves.
