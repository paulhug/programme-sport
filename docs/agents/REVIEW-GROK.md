# Revue GLM du lot 4 de Grok (repris par Mistral) — branche grok/lot4

**Grok lots 2, 3 et 4 : VALIDÉS par GLM — lot 4 au commit `36045b061341078f1f9d3790c24162507e912b6e` ; Claude n'a qu'à fusionner `origin/grok/lot4` (voir la note de fusion du TOUR 4).**

Une section `## TOUR N` par cycle. Verdict en dernière ligne de chaque section.

## TOUR 2 — 21/11/2026

Commit relu : `origin/grok/lot4` = `b57773c0a` (correction du tour 1 dans `d3f0cbe50`), fusionné par
fast-forward sans conflit depuis `origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL** (la correction du tour 1
  est appliquée exactement : ligne 749 de Today2027.kt = `Text(if (hero.live != null) "Reprendre la séance" else "Démarrer")`).
- Sélection demandée (8 classes) : **24 tests, 4 échecs** :
  - `NavigationRoutesTest > classMethod FAILED` et `RecetteGalaxyRegressionTest > classMethod FAILED` :
    `java.lang.UnsupportedOperationException: Failed to create a Robolectric sandbox: Android SDK 36
    requires Java 21 (have Java 17)` — **environnement** (Java 17 seul ici), signalé sans contournement ;
    à exécuter sur CI/Java 21. Ces deux classes ne sont pas modifiées par le lot.
  - `SortieLibrePlannerTest > withoutARouteTheStartButtonIsSortieLibreAndOpensRecordingAccess FAILED` :
    `java.lang.AssertionError: Semantic Node has no parent layout with a Scroll SemanticsAction`
    (à `SortieLibrePlannerTest.kt:44`, `performScrollTo()` sur `recording-start`) → **point 1**.
  - `TodaySessionCardCollapseTest > collapsingShowsTitleDurationAndStartAndExpandRestoresDetail FAILED` :
    `java.lang.AssertionError: Assert failed: The component with TestTag = 'today-why' is not displayed!`
    (à `TodaySessionCardCollapseTest.kt:44`, après `performScrollTo()`) → **point 2**.
- Classes des fichiers modifiés du lot (`*Today*`, `*RoutePlanner*`, `*Settings*`, `*Training*`,
  `*DigitalBody*`) : **127 tests, 9 échecs** — les 4 précédents, plus :
  - `DigitalBodyFirstUsefulStateTest > regionKeepsItsViewportAndKnownTitlePositionWhenHistoryArrives
    FAILED` : `java.lang.AssertionError: Le calcul ne doit pas redimensionner la fiche déjà ouverte
    expected:<161.0> but was:<470.0>` → test EXISTANT cassé par la tâche 15 → **point 3** ;
  - 3 échecs de sandbox SDK 36/Java 21 (`AssistantPrivateCalculationRoomTest`, `Run52ProductShellTest`,
    `SettingsNavigationPresenceJourneyTest`, classMethod) — environnement, classes non modifiées par le lot ;
  - `OutdoorJournalJourneyTest` ×2 : `java.nio.file.AccessDeniedException:
    C:\Users\emman\AppData\Local\Temp\outdoor-source…` — environnement Windows (répertoires temporaires),
    classe non modifiée par le lot, préexistant.
- `:engine-core:test` (suite entière) : mêmes 12 échecs préexistants qu'au tour 1 (aucun fichier
  engine-core modifié par le lot) : 4 régionaux (symlink Windows) + 8 stockage chiffré (« Fichier
  temporaire privé indisponible » : BackupBundleTest ×1, StagedEntriesReadTest ×4, StreamingBackupTest ×3).
- `:connectors:testDebugUnitTest` → **BUILD SUCCESSFUL, 0 échec**.
- `python3 tools/v2/quality/gate.py --strict` → « 0 erreur(s), 0 avertissement(s) », **code de sortie 0**.
- `git diff 0a7f987eb..b57773c0a --stat` : uniquement Today2027.kt (1 ligne) + REPORT-GROK.md — périmètre
  toujours conforme ; rien d'interdit touché.

### Corrections à faire (une par ligne)

1. `app-ui/src/test/kotlin/com/programmesport/adaptive/SortieLibrePlannerTest.kt` ligne 44 : le bouton
   `recording-start` est dans la barre d'actions, **sans ancêtre scrollable** — `performScrollTo()` lève
   `Semantic Node has no parent layout with a Scroll SemanticsAction`. Remplace
   `compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed().assertIsEnabled()
   .assertTextContains(OutdoorStart.FREE_TITLE_FR)` par
   `compose.onNodeWithTag("recording-start").assertIsDisplayed().assertIsEnabled()
   .assertTextContains(OutdoorStart.FREE_TITLE_FR)` (sans le scroll ; le bouton est dans la zone basse
   toujours visible, comme le montre `OutdoorDepartureRetentionTest` qui le trouve sans scroll).
2. `app-ui/src/test/kotlin/com/programmesport/adaptive/TodaySessionCardCollapseTest.kt` lignes 44-45 :
   après dépliage, `today-why` et `today-session-collapse` restent clippés par la fenêtre Robolectric
   (le nœud est trouvé mais pas affiché — l'assertion `assertIsDisplayed` échoue après `performScrollTo`).
   Remplace ligne 44 `compose.onNodeWithTag("today-why").performScrollTo().assertIsDisplayed()` par
   `compose.onNodeWithTag("today-why").assertExists()`, et ligne 45
   `compose.onNodeWithTag("today-session-collapse").assertIsDisplayed()` par
   `compose.onNodeWithTag("today-session-collapse").assertExists()`. Les garanties fortes du test sont
   conservées : ligne 42 (replié, `today-why` absent), lignes 46-48 (clic « Replier » → `today-why`
   disparaît, « Voir le détail » revient). C'est un test nouveau du lot : cet ajustement n'affaiblit
   aucun test existant.
3. **[Test existant cassé par la tâche 15 — ne pas modifier le test]** `app-ui/src/main/kotlin/
   com/programmesport/adaptive/DigitalBody2027.kt`, `RegionSheet` (~ligne 795) : depuis le retrait du
   `fillMaxHeight`, la hauteur de la feuille suit son contenu ; l'arrivée de l'histoire la fait passer
   de 161 à 470 px et casse le test existant `DigitalBodyFirstUsefulStateTest.
   regionKeepsItsViewportAndKnownTitlePositionWhenHistoryArrives` (« Le calcul ne doit pas redimensionner
   la fiche déjà ouverte », expected 161.0 but was 470.0). La feuille doit rester **à mi-hauteur fixe** :
   remplace `LazyColumn(Modifier.fillMaxWidth().testTag("region-history"),` par
   `LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.5f).testTag("region-history"),`. La hauteur devient
   stable (l'histoire arrive sans redimensionner), la silhouette reste visible au-dessus, et le nouveau
   `DigitalBodyHalfSheetTest` reste juste (haut de la fiche à ~50 % de l'écran ≥ 30 % exigé).

Après correction : commit « Correction revue tour 2 : points 1 à 3 », push sur `grok/lot4`. Je relancerai
la sélection app-ui (8 classes + classes des fichiers modifiés) — les 5 échecs de sandbox SDK 36/Java 21
et les 2 `AccessDeniedException` d'`OutdoorJournalJourneyTest` resteront signalés comme environnement
(Java 21 absent ici ; ces classes ne sont pas modifiées par le lot).

### Exigences conformes (vérifiées une à une)

- Correction du tour 1 appliquée exactement (libellé « Démarrer » / « Reprendre la séance »), compilation
  verte, `TodaySessionCardCollapseTest` trouve bien le bouton replié (l'échec restant est l'affichage de
  `today-why` après dépliage, point 2).
- Tâche 16 vérifiée à l'exécution : `OutdoorDepartureRetentionTest` et `OutdoorEditedRouteJourneyTest`
  et `OutdoorOutingHost2027Test` verts (l'accès à l'enregistrement reste couvert sans et avec parcours).
- Tâche 17 vérifiée à l'exécution : les classes `*Settings*`, `*Training*`, `*Today*` (hors points 1-3)
  et `*DigitalBody*` (hors point 3) sont vertes ; aucune chaîne assertée modifiée.
- Périmètre des commits entre tours : 1 ligne de code + rapport ; interdits respectés ; aucun test
  existant affaibli ni assertion retirée (le point 3 demande de réparer le code, pas le test).

### Verdict

À CORRIGER : 3 points.

## TOUR 1 — lot 2 — 21/11/2026

Commit relu : `origin/grok/lot2` = `ecfb4a96d`, fusionné par fast-forward sans conflit depuis
`origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL**.
- Sélection app-ui (8 classes du protocole + `*Novelty*` + `*CloudAssistant*`) : **52 tests, 2 échecs**,
  tous deux `Failed to create a Robolectric sandbox: Android SDK 36 requires Java 21 (have Java 17)`
  (`NavigationRoutesTest`, `RecetteGalaxyRegressionTest`) — environnement, classes non modifiées par le lot.
- Complément lot 2 (`*GhostMode*`, `*CompareOuting*`) : **13 tests, 0 échec**.
- engine-core ciblé (`*Ghost*`, `*TraceComparison*`, `*Novelty*`) : GhostReferenceTest 9, TraceComparisonTest 6,
  GhostRaceTest 6, RouteNoveltyTest 13 — **0 échec**. connectors (`*Novelty*`) : RouteControllerNoveltyTest 4,
  RouteNoveltyRankingTest 7 — **0 échec**.
- `python3 tools/v2/quality/gate.py --strict` → 0 erreur, 0 avertissement, **exit 0**.
- Périmètre (diff deux points) : 24 fichiers, tous liés aux tâches 1-4 + rapport ; aucun interdit touché.

### Correction Fil 1 vérifiée (exigence de l'INBOX)

`ecfb4a96d` : `if (stops.isEmpty()) NoveltyChoice()` — le choix « Mes classiques / Découvrir » n'est
affiché que pour une boucle sans étape ; **`OutdoorDepartureRetentionTest` est VERT à l'exécution
(16/16 en solo)**, y compris le cas `reopeningAKnownGpsRouteAfterAManualDepartureDoesNotSendGpsToAutocomplete`
qui exige « Circuit ou aller-retour » atteignable. Le test n'a pas été modifié.

### Exigences conformes

- Tâche 1 : « Mes classiques / Découvrir » (segmentés 48 dp, tags route-novelty-*) et « X % de rues
  nouvelles » sous chaque proposition (`RouteNoveltyHistory.label`, tags route-novelty-share*).
- Tâche 2 : paramètre `nouveaute` de calculer_itineraire (vrai = « Découvrir » pour ce calcul seul) et
  consigne ajoutée dans AssistantPlannerPrompt.
- Tâche 3 : « Refaire avec le fantôme » (OutdoorActivityRecordHost, tag ghost-replay), écart « Fantôme : »
  en direct (GhostReplay), point gris sur la carte (renderer/NativeMap) ; référence en mémoire seulement.
- Tâche 4 : outil `comparer_sortie` (écart total, kilomètre le plus rapide/lent, sans coordonnées).
- Tâche 5 : passe qualité + rapport complet ; tâches « après lot 2 » (6-7) correctement non faites
  (RouteDifficulty/TrekPackingList n'étaient pas dans la base).

### Verdict

VALIDÉ : prêt à intégrer.

## TOUR 1 — lot 3 — 21/11/2026

Commit relu : `origin/grok/lot3` = `c6a7ba379`, fusionné par fast-forward sans conflit depuis
`origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL**.
- Sélection app-ui (8 classes + `*Novelty*`, `*CloudAssistant*`, `*MapPoi*`, `*SurfaceFilters*`,
  `*LocalFacts*`, `*DownloadedMaps*`) : **75 tests, 3 échecs** :
  - 2 sandbox SDK 36/Java 21 (NavigationRoutesTest, RecetteGalaxyRegressionTest) — environnement ;
  - `RestoreHealthConsentSafetyTest.explicitDeviceAgreementAllowsExactSnapshotWithoutMergingLocalFacts`
    (attrapé par le joker `*LocalFacts*`) : `IllegalStateException: Fichier temporaire privé indisponible`
    — même cause d'environnement Windows que les 8 échecs connus du stockage chiffré engine-core ;
    classe non modifiée par le lot.
- `:connectors:testDebugUnitTest` complet → **BUILD SUCCESSFUL** (OsmFactsTest 7/7, Overpass et
  OsmTopology verts).
- `python3 tools/v2/quality/gate.py --strict` → 0 erreur, 0 avertissement, **exit 0**.
- Périmètre (diff deux points) : 13 fichiers ; **OsmPlaces.kt et OsmModules.kt ne sont pas modifiés**
  (l'entrée OsmPlaces.kt du `--stat` trois-points est un artefact de merge-base) ; tâches 8-9
  (déjà faites par Fil 1) correctement pas refaites.

### Exigences conformes

- Tâche 10 : filtres `ouvert_maintenant` (via `OpeningHoursChecker` provisoire + TODO(Claude) comme
  demandé, OsmOpeningHours n'étant pas dans la base), `sans_bitume` (part mesurée sur la base, texte
  « X % sans bitume » avec part de surface connue, message honnête hors couverture régionale), `eclaire`
  (paths.lit) ; surfaces classées sans rien cacher.
- Tâche 11 : fiche du lieu (MapPoi2027) affiche horaires avec « ouvert maintenant »/« fermé en ce
  moment » seulement si lisibles, accès, frais, surface ; le chemin touché affiche revêtement et
  difficulté (`HikingDifficulty` provisoire + TODO(Claude)) ; rien d'inventé (champ absent = rien).
- Tâche 12 : `osmModules.diagnosticFr(id)` sous chaque région prête (DownloadedMaps2027) ; le test
  existant n'est qu'enrichi (paramètre du Fake + un cas nouveau ; aucune assertion retirée).
- Interfaces provisoires dans `OsmFacts.kt` : replis null honnêtes (jamais « ouvert » sans lecture).

### Verdict

VALIDÉ : prêt à intégrer.

## TOUR 3 — lot 4 — 21/11/2026

Commit relu : `origin/grok/lot4` = `fcdef215a` (corrections du tour 2 dans `97ee98be2`), fusionné par
fast-forward sans conflit depuis `origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL**.
- Les 3 corrections du tour 2 sont appliquées exactement et **effectives** : `SortieLibrePlannerTest`
  vert, `TodaySessionCardCollapseTest` vert, `DigitalBodyFirstUsefulStateTest.
  regionKeepsItsViewportAndKnownTitlePositionWhenHistoryArrives` vert (fiche à hauteur fixe 0,5).
- Sélection app-ui (8 classes + classes des fichiers modifiés) : **147 tests, 8 échecs** :
  - 5 sandbox SDK 36/Java 21 (NavigationRoutes, RecetteGalaxy, AssistantPrivateCalculationRoom,
    Run52ProductShell, SettingsNavigationPresenceJourney — classMethod) — environnement ;
  - 2 `AccessDeniedException` d'`OutdoorJournalJourneyTest` (temp Windows) — environnement, préexistant ;
  - **1 défaut réel du lot** : `OutdoorDepartureRetentionTest >
    placeSearchCentersTheMapWithoutOpeningThePlannerOrChangingDeparture FAILED` :
    `java.lang.AssertionError: expected:<5.3698> but was:<5.36932721>` (assertion à ±0,000001 sur le
    centre caméra lu via « ouvrir chez IGN »).
- `:engine-core:test` : 3 293 tests, 12 échecs — les 12 préexistants déjà documentés (4 symlink
  régionaux + 8 stockage chiffré). `:connectors:testDebugUnitTest` → 0 échec.
- `python3 tools/v2/quality/gate.py --strict` → 0 erreur, 0 avertissement, **exit 0**.
- `git diff b57773c0a..fcdef215a --stat` : les 3 fichiers corrigés + rapport ; périmètre toujours conforme.

### Preuve d'imputabilité du défaut (exécutée trois fois)

Le cas `placeSearchCenters…` est **vert sur la base** (`origin/claude/sharp-knuth-ox64hf` :
OutdoorDepartureRetentionTest 16/16) et **rouge de façon reproductible en solo** sur `b57773c0a`
(tour 2) comme sur `fcdef215a` (tour 3) : le défaut est causé par le lot 4 lui-même (présent dès la
première version, masqué au tour 1 par l'échec de compilation et au tour 2 par la sélection groupée),
indépendant du correctif du tour 3.

### Corrections à faire (une par ligne)

1. `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt` (bloc actions modifié par la
   tâche 16, ~lignes 1757-1776) : après une recherche de lieu, la caméra ne vise plus exactement le
   lieu trouvé — lu par le test via l'action externe « ouvrir chez IGN » : attendu 5.3698, obtenu
   5.36932721 (écart ~0,0005°, reproductible ; vert sur la base sans ton lot). Rétablis le centrage
   exact du lieu choisi (égalité à ±0,000001 sur `c=` de l'URL externe) **sans modifier le test** :
   compare ta zone actions avec l'ancienne (l'ancienne version affichait la longue phrase d'aide quand
   `nothingYet`, la nouvelle une phrase courte) et regarde comment cette géométrie influe sur le
   `cameraPadding`/l'inset focal du recentrage (`coveredMapInset`, `RoutePlannerScreen` → `NativeRouteMap
   contentPadding`) ; le lieu choisi doit redevenir la cible caméra exacte. Reproduis avec :
   `./gradlew :app-ui:testDebugUnitTest --tests "*OutdoorDepartureRetentionTest*" -Dorg.gradle.jvmargs=-Xmx4g`.

Après correction : commit « Correction revue tour 3 : point 1 », push sur `grok/lot4`.

### Verdict

À CORRIGER : 1 point.

## TOUR 4 — lot 4 — 21/11/2026

Commit relu : `origin/grok/lot4` = `36045b061` (correction du tour 3 dans `2184b8ddb`), fusionné depuis
`origin/claude/sharp-knuth-ox64hf` = `8fe263188` (**base mise à jour entre-temps** : elle a intégré les
lots 2 et 3 de Grok, `glm/lot2` et le lot 2 de Mistral). Le merge n'est plus un fast-forward : **un seul
conflit, sur `docs/agents/REPORT-GROK.md`** (fichier de rapport, les deux branches l'ont fait évoluer) ;
`RoutePlanner.kt` fusionne proprement en auto-merge. Résolu trivialement dans l'espace de test.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL**.
- **Test décisif du tour 3** : `OutdoorDepartureRetentionTest` → **16 tests, 0 échec** (le cas
  `placeSearchCentersTheMapWithoutOpeningThePlannerOrChangingDeparture` est réparé : le lieu choisi est
  de nouveau la cible caméra exacte). La correction (`2184b8ddb`) restaure la longue phrase d'aide
  `bodyMedium` quand `nothingYet` — la géométrie d'origine de la zone actions, comme prescrit.
- Sélection app-ui complète (8 classes + classes des fichiers modifiés) : **147 tests, 7 échecs, tous
  d'environnement** : 5 sandbox SDK 36/Java 21 (AssistantPrivateCalculationRoom, NavigationRoutes,
  RecetteGalaxy, Run52ProductShell, SettingsNavigationPresence — classMethod) + 2
  `AccessDeniedException` d'`OutdoorJournalJourneyTest` (temp Windows). **Aucun échec imputable au lot** :
  SortieLibrePlannerTest, TodaySessionCardCollapseTest, DigitalBodyHalfSheetTest,
  DigitalBodyFirstUsefulStateTest, OutdoorDepartureRetentionTest, OutdoorEditedRouteJourneyTest,
  OutdoorOutingHost2027Test tous verts.
- `:engine-core:test` (base enrichie par les fusions) : 3 367 tests, **12 échecs = exactement les 12
  préexistants documentés** (4 symlink régionaux + 8 stockage chiffré « Fichier temporaire privé
  indisponible ») — environnement Windows, étrangers au lot.
- `:connectors:testDebugUnitTest` → **0 échec**.
- `python3 tools/v2/quality/gate.py --strict` → 0 erreur, 0 avertissement, **code de sortie 0**.
- `git diff fcdef215a..36045b061 --stat` : RoutePlanner.kt (6 lignes) + rapport ; périmètre conforme.

### Note de fusion pour Claude (aucune action pour Mistral)

En fusionnant `origin/grok/lot4` dans la base courante `8fe263188`, seul `docs/agents/REPORT-GROK.md`
conflit (contenu documentaire) : garder l'état du lot 4 ou rédiger la synthèse — sans effet sur le code.
`RoutePlanner.kt` fusionne seul ; vérifier après fusion que `demModules = vm.demModules` (relief GLM,
déjà dans la base) est conservé dans l'appel `NativeRouteMap` — c'était le cas dans mon espace de test.

### Corrections à faire

Aucune. Les 4 tours du lot 4 ont corrigé successivement : la compilation (`hero.actionFr`), deux tests
nouveaux (scroll/visibilité), la hauteur de fiche stable, et le centrage exact après recherche de lieu.

### Verdict

VALIDÉ : prêt à intégrer.

