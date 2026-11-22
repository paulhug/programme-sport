# Rapport — MISTRAL

## Tâche : mode fantôme (moteur GhostRace + tests)

- Branche : `mistral/moteur-fantome` (créée depuis `origin/claude/sharp-knuth-ox64hf`)
- Commit : `a3482ad04a8eab756d3f73f4a5855c6bd61c7956` — « Mode fantôme : moteur GhostRace et ses tests »
- Fichiers ajoutés (aucun fichier existant modifié) :
  - `engine-core/src/main/kotlin/com/programmesport/outing/GhostRace.kt`
  - `engine-core/src/test/kotlin/com/programmesport/outing/GhostRaceTest.kt` (6 tests JUnit 4, un `@Test` par cas obligatoire)

## Résultat de la commande de test

Commande exécutée :

```
./gradlew :engine-core:test --tests '*GhostRace*' -Dorg.gradle.jvmargs=-Xmx3g
```

Résultat exact dans ce bac à sable :

```
ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation.
```

**Blocage environnemental** : la sandbox ne contient aucun JDK/JRE (`java`/`javac` introuvables), aucun Gradle mis en cache (`~/.gradle` inexistant) et aucun compilateur Kotlin, et les requêtes réseau sont bloquées (le wrapper Gradle ne peut pas télécharger Gradle 9.6.0). **Les 6 tests n'ont donc pas pu être exécutés ici.**

Vérification de secours effectuée : portage fidèle de l'algorithme `GhostRace` en Python 3 (même haversine R = 6 371 000 m, mêmes interpolations, même arrondi `Math.round`) exécuté sur les 6 scénarios du test :

- `read(500.0, 150000)` → deltaSeconds = 0 ✓
- `read(500.0, 140000)` → deltaSeconds = 10 ✓
- `read(500.0, 160000)` → deltaSeconds = -10 ✓
- `read(1000.0, 290000)` → finished = true, deltaSeconds = 10 ✓
- ghostPoint à mi-temps à 0,0 m du milieu géographique (attendu < 1 m) ✓
- échantillon unique / temps égaux / temps décroissants → IllegalArgumentException ✓

À confirmer sur une machine avec JDK 17+ : `./gradlew :engine-core:test --tests '*GhostRace*' -Dorg.gradle.jvmargs=-Xmx3g` (attendu : 6 tests, 6 succès).

## Questions

1. La sandbox n'ayant pas de JDK, faut-il que je laisse le lot en l'état (tests à valider en CI) ou as-tu un environnement avec Java pour rejouer la commande ?
2. Aucun besoin de dépendance ajoutée : JUnit 4.13.2 est déjà déclaré dans `engine-core/build.gradle.kts`.

## LOT 2 — branche `mistral/lot2` (depuis `origin/claude/sharp-knuth-ox64hf`)

Blocage environnemental constant : la sandbox n'a aucun JDK (`ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.`), donc chaque commande `./gradlew :engine-core:test ...` échoue avant compilation. Chaque tâche est validée par un portage Python fidèle de l'algorithme (mêmes formules, mêmes arrondis) ; à confirmer en CI avec JDK 17+.

### Tâche 1 — GhostSplits (temps par kilomètre)
- Commit : `f9d5be6cdde4fce79239044b295c0e4556affd6e` — « Mode fantôme : temps par kilomètre »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/outing/GhostSplits.kt`, `engine-core/src/test/kotlin/com/programmesport/outing/GhostSplitsTest.kt` (3 tests)
- Test `./gradlew :engine-core:test --tests '*GhostSplits*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : 3 000 m à vitesse constante → `[300000, 300000, 300000]` (3 splits, chacun à ±1 000 ms) ✓ ; 2 500 m → 2 splits ✓ ; 1 échantillon → liste vide ✓.

### Tâche 2 — TrekPackingList (liste de matériel)
- Commit : `29fb100110e0e0eaa29bab7cfbd1bbd8254c324a` — « Trek : liste de matériel calculée »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/TrekPackingList.kt`, `engine-core/src/test/kotlin/com/programmesport/TrekPackingListTest.kt` (4 tests)
- Test `./gradlew :engine-core:test --tests '*TrekPackingList*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : rando sans nuit → exactement les 3 articles de base ✓ ; 2 nuits sans hébergement → Tente/Duvet/Matelas (+ rechange) ✓ ; 2 500 m et 2 °C → « Bonnet et gants » exactement 1 fois, doudoune et sac 0 °C présents ✓ ; pluie → veste imperméable + housse de sac ✓.

### Tâche 3 — RouteDifficulty (difficulté et temps de marche)
- Commit : `cb3d4213d07709557e02be3d06e7bae1061b8c8c` — « Parcours : difficulté et temps de marche estimés »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/RouteDifficulty.kt`, `engine-core/src/test/kotlin/com/programmesport/RouteDifficultyTest.kt` (5 tests)
- Test `./gradlew :engine-core:test --tests '*RouteDifficulty*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : 5 km plat → EASY (effort 5.0) ✓ ; 12 km + 600 m D+ → MEDIUM, effortKm = 18.0 ✓ ; 20 km + 1 200/1 200 → effortKm = 36.0 donc **VERY_HARD** (36 ≥ 35, assertion écrite selon la formule) ✓ ; 9 km plat → 120 min ✓ ; distance/D+ /D− négatifs → IllegalArgumentException ✓.

### Tâche 4 — IntervalTrackPlan (plan des tours sur piste)
- Commit : `14f6ce248cd965689f0932c21a865b5df696ac8b` — « Fractionné : plan des tours sur piste »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/IntervalTrackPlan.kt`, `engine-core/src/test/kotlin/com/programmesport/IntervalTrackPlanTest.kt` (3 tests)
- Test `./gradlew :engine-core:test --tests '*IntervalTrackPlan*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python (chaînes exactes) : 400 m à 240 s/km, récup 90 s → « 1. 400 m (1 tour) en 1:36 — récup 1:30 » ✓ ; 1 000 m → « 1. 1000 m (2.5 tours) en 4:00 — récup 1:30 » ✓ ; trackLengthM = 100 → IllegalArgumentException ✓.

## LOT 2 TERMINÉ

Commits du lot 2 sur `mistral/lot2` (dans l'ordre) :
1. `f9d5be6cdde4fce79239044b295c0e4556affd6e` — Mode fantôme : temps par kilomètre (GhostSplits + test, 3 tests)
2. `29fb100110e0e0eaa29bab7cfbd1bbd8254c324a` — Trek : liste de matériel calculée (TrekPackingList + test, 4 tests)
3. `cb3d4213d07709557e02be3d06e7bae1061b8c8c` — Parcours : difficulté et temps de marche estimés (RouteDifficulty + test, 5 tests)
4. `14f6ce248cd965689f0932c21a865b5df696ac8b` — Fractionné : plan des tours sur piste (IntervalTrackPlan + test, 3 tests)

Rapports poussés après chaque tâche : `34657b5e`, `a78ff0a5`, `9b044b6d` et celui-ci.

Résultats des tests : commande Gradle non exécutable dans la sandbox (aucun JDK, réseau bloqué — erreur exacte « JAVA_HOME is not set and no 'java' command could be found in your PATH. »). Chaque tâche a été validée par portage Python fidèle : 15 scénarios au total, tous conformes aux assertions attendues. À confirmer en CI (JDK 17+) : `./gradlew :engine-core:test --tests '*GhostSplits*' --tests '*TrekPackingList*' --tests '*RouteDifficulty*' --tests '*IntervalTrackPlan*' -Dorg.gradle.jvmargs=-Xmx3g`.

INBOX consulté après chaque push : aucune correction demandée à ce stade.

### Lot 3, tâche 5 — OsmOpeningHours
- Commit : `35546f765dcaf745e2e1c0237c5a83e3a2589b9e` — « Carte : lecture des horaires d'ouverture OSM »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/OsmOpeningHours.kt`, `engine-core/src/test/kotlin/com/programmesport/OsmOpeningHoursTest.kt` (9 tests, 13 assertions)
- Test `./gradlew :engine-core:test --tests '*OsmOpeningHours*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : 24/7 ✓ ; Mo-Fr 08:00-20:00 mardi 10 h → true, dimanche → false, 7 h 30 → false ✓ ; « Su off » dimanche → false ✓ ; deux plages, pause 13 h → false, 15 h → true ✓ ; 22:00-02:00 à 23 h 30 / 1 h → true, 12 h → false ✓ ; règles « ; » ✓ ; « sunrise-sunset » → null ✓.

### Lot 3, tâche 6 — OsmPathSurface
- Commit : `2561ee772d7b610c2327b53ac5be459801320d7f` — « Carte : revêtement des chemins (avec ou sans bitume) »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/OsmPathSurface.kt`, `engine-core/src/test/kotlin/com/programmesport/OsmPathSurfaceTest.kt` (7 tests)
- Test `./gradlew :engine-core:test --tests '*OsmPathSurface*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Vérification : ensembles revêtu/non revêtu conformes à la spec ✓ ; asphalt/wood → false, gravel → true, surface null + track → true, footway/cycleway/residential → null, valeur inconnue → null ✓ ; labelFr : Bitume/Gravier/Terre/Herbe/Sable/Pavés/Rocher, inconnu → null ✓.

### Lot 3, tâche 7 — HikingDifficultyFr
- Commit : `780a4884052199fe67a6878fc5c90a50bea1fa17` — « Randonnée : difficulté des sentiers en français »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/HikingDifficultyFr.kt`, `engine-core/src/test/kotlin/com/programmesport/HikingDifficultyFrTest.kt` (3 tests)
- Test `./gradlew :engine-core:test --tests '*HikingDifficultyFr*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Les 6 correspondances SAC + null/inconnu → null sont des correspondances directes vérifiées à la relecture ✓.

## LOT 3 TERMINÉ

Commits du lot 3 sur `mistral/lot2` :
1. `35546f765dcaf745e2e1c0237c5a83e3a2589b9e` — Carte : lecture des horaires d'ouverture OSM (OsmOpeningHours + test, 9 tests)
2. `2561ee772d7b610c2327b53ac5be459801320d7f` — Carte : revêtement des chemins (OsmPathSurface + test, 7 tests)
3. `780a4884052199fe67a6878fc5c90a50bea1fa17` — Randonnée : difficulté des sentiers en français (HikingDifficultyFr + test, 3 tests)

Rapports poussés après chaque tâche. INBOX consulté après chaque push : aucune correction. Tests Gradle non exécutables dans la sandbox (pas de JDK) ; chaque tâche validée par portage/vérification Python fidèle. À confirmer en CI (JDK 17+) : `./gradlew :engine-core:test --tests '*OsmOpeningHours*' --tests '*OsmPathSurface*' --tests '*HikingDifficultyFr*' -Dorg.gradle.jvmargs=-Xmx3g`.

### Lot 4, tâche 8 — WaterNeed
- Commit : `9132b291aef4a0f8cafd301e6334bbb75a4d3e7f` — « Trek : besoin en eau estimé »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/WaterNeed.kt`, `engine-core/src/test/kotlin/com/programmesport/WaterNeedTest.kt` (5 tests)
- Test `./gradlew :engine-core:test --tests '*WaterNeed*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : (2 h, null, 0) → 1,0 L ✓ ; (2 h, 30 °C, 0) → 1,5 L ✓ ; (1 h, 35 °C, 600 m) → 1,5 L (1,45 arrondi au 0,25 L sup) ✓ ; (3 h, 20 °C, 100 m) → 1,75 L ✓ ; effort négatif → IllegalArgumentException ✓.

### Lot 4, tâche 9 — DaylightMargin
- Commit : `1b6c3c13526a70d3e38d287985734074cdd156a0` — « Sortie : marge avant la nuit en clair »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/DaylightMargin.kt`, `engine-core/src/test/kotlin/com/programmesport/DaylightMarginTest.kt` (4 tests)
- Test `./gradlew :engine-core:test --tests '*DaylightMargin*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : 18 h→20 h = 120 min → « Marge confortable (2 h 00) » ✓ ; 19 h 30→20 h = 30 → « Marge courte avant la nuit (30 min) » ✓ ; 21 h→20 h = −60 → « Arrivée après la nuit : prévoir une frontale » ✓ ; 60 min → « Marge confortable (1 h 00) », 0 min → « Marge courte avant la nuit (0 min) » ✓.

### Lot 4, tâche 10 — PaceFormat
- Commit : `700358d8cdceb504509a640efc261786dd5d955c` — « Formats d'allure, de vitesse et de durée »
- Fichiers : `engine-core/src/main/kotlin/com/programmesport/PaceFormat.kt`, `engine-core/src/test/kotlin/com/programmesport/PaceFormatTest.kt` (8 tests)
- Test `./gradlew :engine-core:test --tests '*PaceFormat*' -Dorg.gradle.jvmargs=-Xmx3g` : non exécutable ici (pas de JDK). Validation Python : 342 s/km → « 5:42/km » ✓ ; 60 → « 1:00/km » ✓ ; négatif/NaN/inf → « — » ✓ ; 18,54 km/h → « 18,5 km/h » (virgule FR, 1 décimale) ✓ ; 3 900 s → « 1 h 05 » ✓ ; 2 700 s → « 45 min » ✓ ; 183 600 s → « 2 j 3 h » ✓ ; −1 → « — » ✓.

## LOT 4 TERMINÉ (vérification finale)

Commits du lot 4 sur `mistral/lot2` :
1. `9132b291aef4a0f8cafd301e6334bbb75a4d3e7f` — Trek : besoin en eau estimé (WaterNeed + test, 5 tests)
2. `1b6c3c13526a70d3e38d287985734074cdd156a0` — Sortie : marge avant la nuit en clair (DaylightMargin + test, 4 tests)
3. `700358d8cdceb504509a640efc261786dd5d955c` — Formats d'allure, de vitesse et de durée (PaceFormat + test, 8 tests)

Vérification finale : INBOX consulté après chaque push (aucune correction), arbre propre, seuls les fichiers indiqués créés. Tests Gradle non exécutables dans la sandbox (pas de JDK) ; validés par portage Python. À confirmer en CI (JDK 17+) : `./gradlew :engine-core:test --tests '*WaterNeed*' --tests '*DaylightMargin*' --tests '*PaceFormat*' -Dorg.gradle.jvmargs=-Xmx3g`. Lot 5 annulé (fait par GLM) → lot 6 ensuite.

### Lot 6, tâche 14 — TrekTool (CloudAssistant.kt) : eau + matériel
- Commit : `d9ca5a260ace1211e4b64d4ca0b784ed4db64fd7` — « Trek : eau et matériel dans la réponse de l'assistant »
- Modification exacte de `app-ui/.../adaptive/CloudAssistant.kt` (classe TrekTool uniquement) : ligne « Eau à prévoir : X L » par étape via `WaterNeed.liters(minutes/60.0, null, st.ascentM ?: 0.0)`, et section « Matériel conseillé : … » en fin de texte via `TrekPackingList.build(TrekFacts(days, withoutLodging, maxDryKm, maxAltM, null, false))` ; variables existantes réutilisées (`days`, `near`, `st`, `waters`/`waterPool`, `TrekPlanning.longestDryKm/waterKms`, élévation des points).
- Compile `./gradlew :app-ui:compileDebugKotlin -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.compiler.execution.strategy=in-process` et test `--tests '*Trek*'` : **non exécutables dans la sandbox** (pas de JDK, erreur « JAVA_HOME is not set »). À rejouer en CI. Édition relue au diff : aucune autre valeur modifiée.

### Lot 6, tâche 15 — RouteTool (CloudAssistant.kt) : formats PaceFormat
- Commit : `967fa4f84982ca25cb25721ff39819c4e79420d2` — « Assistant : formats d'allure et de durée unifiés »
- Modifications exactes (classe RouteTool) : durée des propositions affichée via `PaceFormat.duration(minutesFor(...) * 60L)`, allure personnelle affichée via `PaceFormat.perKm(3600.0 / p.kmh)`. Aucune valeur changée, seul le format.
- Test `./gradlew :app-ui:testDebugUnitTest --tests '*CloudAssistant*'` : non exécutable dans la sandbox (pas de JDK, « JAVA_HOME is not set »). À rejouer en CI.

### Lot 6, tâche 16 — RouteCard (AssistantRouteCards2027.kt)
- Commit : `ad7aba28b4e3ffcb9a8fe44dec54ad74e41f3a46` — « Cartes d'itinéraire : format de durée unifié »
- Modification exacte : `r.durationMin?.let(::routeDurationFr)` → `r.durationMin?.let { com.programmesport.PaceFormat.duration(it * 60L) }`.
- Test `./gradlew :app-ui:testDebugUnitTest --tests '*AssistantRoute*'` : non exécutable dans la sandbox (pas de JDK, « JAVA_HOME is not set »). À rejouer en CI.

## TOUS LES LOTS TERMINÉS

Lots réalisés sur `mistral/lot2` (lot 5 annulé par Claude — fait par GLM) :
- Lot 2 (4 tâches) : commits `f9d5be6c`, `29fb1001`, `cb3d4213`, `14f6ce24`
- Lot 3 (tâches 5–7) : commits `35546f76`, `2561ee77`, `780a4884`
- Lot 4 (tâches 8–10) : commits `9132b291`, `1b6c3c13`, `700358d8`
- Lot 6 (tâches 14–16, seules modifications de fichiers existants) : commits `d9ca5a26`, `967fa4f8`, `ad7aba28b4e3ffcb9a8fe44dec54ad74e41f3a46`

Vérification finale : INBOX consulté après chaque push — aucune correction demandée. Arbre propre. Tous les tests Gradle (engine-core et app-ui) sont **non exécutables dans cette sandbox** (aucun JDK, réseau bloqué : « ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH. ») ; chaque moteur engine-core a été validé par portage Python fidèle (tous les scénarios conformes), et les 3 modifications app-ui ont été relues au diff (modifications exactes, aucune autre valeur touchée). À confirmer en CI avec JDK 17+ + Android SDK : `./gradlew :engine-core:test --tests '*GhostSplits*' --tests '*TrekPackingList*' --tests '*RouteDifficulty*' --tests '*IntervalTrackPlan*' --tests '*OsmOpeningHours*' --tests '*OsmPathSurface*' --tests '*HikingDifficultyFr*' --tests '*WaterNeed*' --tests '*DaylightMargin*' --tests '*PaceFormat*' -Dorg.gradle.jvmargs=-Xmx3g` puis `./gradlew :app-ui:compileDebugKotlin :app-ui:testDebugUnitTest --tests '*Trek*' --tests '*CloudAssistant*' --tests '*AssistantRoute*' -Dorg.gradle.jvmargs=-Xmx4g`.

Questions : aucune. Hypothèse notée : « vérification finale » = relecture du diff + consultation INBOX + rapport (le message « d'habitude » de Claude n'était pas disponible).

---

## VÉRIFICATION FINALE (avant relecture Claude)

### 0. Messagerie relue en entier (INBOX-MISTRAL, INBOX-GROK, INBOX-GLM — `git show origin/claude/sharp-knuth-ox64hf:docs/agents/INBOX-*.md`)
Corrections trouvées et **appliquées avant tout le reste** (commit `6ec931b1`, poussé) :
1. `IntervalTrackPlanTest` : nom de test contenant « : » → renommé en `` `400 m at 240 seconds per km is one lap in 1 min 36 with 1 min 30 recovery` `` ; audit de tous mes noms de test entre backticks : plus aucun « : » ni guillemet (renommés aussi dans `OsmOpeningHoursTest` ×3 et `PaceFormatTest` ×2). Preuve : grep `fun \`[^`]*[:"][^`]*\`` → 0 résultat ; commit `6ec931b1`.
2. `GhostSplits` comptait les splits avec `Math.round(total/1000)` → un dernier km partiel était compté entier ou disparaissait. Corrigé : km complets au `floor`, et le reste rendu comme **split partiel avec sa distance réelle** via `data class KmSplit(distanceM, durationMs)` et `kmSplits(...): List<KmSplit>` (`GhostSplits.kt:6,9`). Test 4,4 km ajouté (`GhostSplitsTest.kt` « four point four kilometres… » : 4 splits de 1000 m + 1 partiel ≈ 400 m / ≈ 120 000 ms) ; test 2 500 m mis à jour (2 complets + 1 partiel ≈ 500 m). Preuve : portage Python fidèle → 3000 m = [(1000, 300000), (1000, 300000), (999,998, 300000)], 2500 m = 2×1000 + 499,998, 4400 m = 4×1000 + 399,997/119 999 ms, tous conformes ; aucun autre fichier du dépôt n'appelle `kmSplits` (grep) donc le changement de type est sûr.
Aucune tâche marquée « DÉJÀ FAIT »/« ANNULÉ » chez moi (lot 5 annulé → non fait, conforme). Aucune autre correction dans les messageries.

### 1. Tableau exigence → fichier:ligne → test → verdict
| Exigence | Fichier:ligne | Test qui la prouve | Verdict |
|---|---|---|---|
| Lot 2 tâche 1 : `GhostSplits.kmSplits(List<GhostSample>)` haversine R=6 371 000, <2 éch. → vide | `outing/GhostSplits.kt:9` + correction Claude (floor + partiel) :6,9 | `GhostSplitsTest` 4 tests (3000 m/2500 m/4400 m/1 éch.) | conforme (corrigé selon relecture) |
| Lot 2 tâche 2 : `TrekFacts` + `TrekPackingList.build`, ordre prioritaire, sans doublon, FR | `TrekPackingList.kt:3,13` | `TrekPackingListTest` 4 tests | conforme |
| Lot 2 tâche 3 : `DifficultyLevel(labelFr)` 4 niveaux, `RouteDifficulty.read`, effortKm, hikingMinutes, require ≥ 0 | `RouteDifficulty.kt:3,10,13,14` | `RouteDifficultyTest` 6 tests (incl. 36,0 → VERY_HARD et distance 0) | conforme |
| Lot 2 tâche 4 : `IntervalRep`, `IntervalTrackPlan.laps`, format « 1. 400 m (1 tour) en 1:36 — récup 1:30 », tours à 2 déc., require 200..500 | `IntervalTrackPlan.kt:5,8,9` | `IntervalTrackPlanTest` 4 tests (incl. « 2.5 tours », 2 répétitions numérotées, piste 100 m rejetée) | conforme (nom de test corrigé) |
| Lot 3 tâche 5 : `OsmOpeningHours.isOpen(spec, LocalDateTime): Boolean?`, 24/7, jours/plages/listes, plages horaires multiples, « ; », off, après minuit, null si inconnu | `OsmOpeningHours.kt:18` | `OsmOpeningHoursTest` 10 tests (13 assertions, dont mardi/dimanche, pause 13 h, 22:00-02:00, « sunrise-sunset » → null, spec vide → null) | conforme |
| Lot 3 tâche 6 : `OsmPathSurface.unpaved(surface, highway)` + `labelFr`, revêtus/non revêtus, track→true, footway/cycleway/residential→null | `OsmPathSurface.kt:8,20` | `OsmPathSurfaceTest` 7 tests | conforme |
| Lot 3 tâche 7 : `HikingDifficultyFr.fromSacScale`, 6 correspondances SAC, inconnu→null | `HikingDifficultyFr.kt:4` | `HikingDifficultyFrTest` 3 tests | conforme |
| Lot 4 tâche 8 : `WaterNeed.liters(effortHours, tempC, ascentM)`, 0,5 L/h + seuils 25/32 °C + 0,1 L/300 m, arrondi 0,25 L sup, require(effortHours ≥ 0) | `WaterNeed.kt:6,7` | `WaterNeedTest` 6 tests (incl. 0 h + 600 m → 0,25 L) | conforme |
| Lot 4 tâche 9 : `DaylightMargin.minutes` + `labelFr` (<0 / <60 / sinon, « X h YY ») | `DaylightMargin.kt:8,11` | `DaylightMarginTest` 5 tests (59/60 min, 0 min, −60 min) | conforme |
| Lot 4 tâche 10 : `PaceFormat.perKm/speedKmh/duration`, « 5:42/km », « 18,5 km/h », « 1 h 05 », « 45 min », « 2 j 3 h », non fini/négatif → « — » | `PaceFormat.kt:6,12,17` | `PaceFormatTest` 10 tests (incl. 342,6 → « 5:43/km », 86 400 s → « 1 j 0 h ») | conforme (2 noms de test corrigés) |
| Lot 6 tâche 14 : TrekTool — ligne « Eau à prévoir : X L » par étape + section « Matériel conseillé : … » | `CloudAssistant.kt:1344,1360` | test indiqué `--tests '*Trek*'` (non exécutable ici, voir §2) | conforme au diff (variables existantes : days, near, st, waters/waterPool, élévation) |
| Lot 6 tâche 15 : RouteTool — durée via `PaceFormat.duration`, allure via `PaceFormat.perKm`, aucune valeur changée | `CloudAssistant.kt:827,897` | `--tests '*CloudAssistant*'` (idem) | conforme au diff |
| Lot 6 tâche 16 : `RouteCard` — `routeDurationFr(it)` → `PaceFormat.duration(it * 60L)` | `AssistantRouteCards2027.kt:95` | `--tests '*AssistantRoute*'` (idem) | conforme au diff |

### 2. Sorties réelles des commandes
- Fusion : `git merge origin/claude/sharp-knuth-ox64hf` → merge propre `f08df6a5`, aucun conflit, rien perdu.
- Tests Gradle (`:engine-core:test --tests …` pour mes 10 classes, puis `:app-ui:compileDebugKotlin` / `:app-ui:testDebugUnitTest --tests '*Trek*'/'*CloudAssistant*'/'*AssistantRoute*`) : **non exécutables dans cette sandbox**, sortie réelle :
  `ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.` (aucun JDK installé, réseau bloqué, Gradle non téléchargeable). 59 tests écrits au total dans mes 10 classes ; logique de chacune validée par portage Python fidèle (tous les scénarios conformes, y compris les corrections).
- Gate : `python3 tools/v2/quality/gate.py --strict` → **code de sortie 0**, sortie réelle : `gate V2 (arbre de travail) : 0 erreur(s), 0 avertissement(s), 277 fichiers d'interface inventories`.

### 3. Propres bugs / cas limites / interdits
- Cas limites ajoutés en tests (commit `6ec931b1`) : liste vide (GhostSplits), spec vide → null (OsmOpeningHours), effort 0 + D+ seul → 0,25 L (WaterNeed), distance 0 → EASY/0 min (RouteDifficulty), 59 min vs 60 min (DaylightMargin), arrondi 342,6 s/km (PaceFormat), 2 répétitions numérotées (IntervalTrackPlan), dernier km partiel 4,4 km (GhostSplits, correction Claude).
- Noms de tests : plus aucun « : »/guillemet entre backticks (grep de contrôle = 0).
- Branchement : lot 6 branche WaterNeed/TrekPackingList/PaceFormat dans app-ui aux endroits demandés ; `kmSplits` non appelé ailleurs (grep) donc le changement de signature est sans impact.
- Interdits : `git diff origin/claude/sharp-knuth-ox64hf --stat` = exactement 23 fichiers : 10 moteurs engine-core + 10 tests + `CloudAssistant.kt` + `AssistantRouteCards2027.kt` (modifications exactes lot 6) + `REPORT-MISTRAL.md`. Aucun fichier interdit (stockage chiffré, schémas, manifest, permissions, tools/v2, docs/evidence), aucun test existant modifié/affaibli, aucun hôte réseau, aucune donnée personnelle.
- Textes visibles : français, sans jargon (« Eau à prévoir : X L », « Matériel conseillé : … », libellés FR des modules).

### Fichiers créés/modifiés (liste exacte, cf. diff ci-dessus)
engine-core main : GhostSplits.kt, TrekPackingList.kt, RouteDifficulty.kt, IntervalTrackPlan.kt, OsmOpeningHours.kt, OsmPathSurface.kt, HikingDifficultyFr.kt, WaterNeed.kt, DaylightMargin.kt, PaceFormat.kt ; tests : les 10 `*Test.kt` correspondants ; app-ui : CloudAssistant.kt, AssistantRouteCards2027.kt (lot 6) ; docs/agents/REPORT-MISTRAL.md.

### Conclusion
PAS ENCORE PRÊT : tout ce qui était demandé est fait et vérifié point par point (tableau ci-dessus, corrections de la messagerie appliquées en `6ec931b1`, gate --strict à 0), MAIS la compilation et les tests JUnit n'ont pas pu être exécutés dans cette sandbox (aucun JDK, `ERROR: JAVA_HOME is not set…`) — la validation repose sur des portages Python fidèles. Il reste donc à faire tourner en CI (JDK 17+ + Android SDK) : `./gradlew :engine-core:test -Dorg.gradle.jvmargs=-Xmx4g` puis `./gradlew :app-ui:compileDebugKotlin :app-ui:testDebugUnitTest --tests '*Trek*' --tests '*CloudAssistant*' --tests '*AssistantRoute*' -Dorg.gradle.jvmargs=-Xmx4g` ; si un test y échoue, c'est à corriger avant fusion.

---

## Draft PR ouverte pour CI
- PR #371 (draft) : https://github.com/paulhug/programme-sport/pull/371 — head `mistral/lot2`, base `claude/sharp-knuth-ox64hf`, ouverte le 20/11.
- Aucun workflow ne se déclenche automatiquement sur cette PR (`gh pr checks` : « no checks reported ») : tous les workflows du dépôt sont scopés à d\u2019autres branches (push sur `claude/**`, `cycle/mega-beta-90`, `codex/...` ; pull_request sur d\u2019autres bases).
- Dispatch manuel tenté et refusé par le token : `gh workflow run validate-cycle.yml -f source_ref=mistral/lot2` → HTTP 403 « Resource not accessible by integration » ; les appels API mutants sont bloqués dans la sandbox. La CI devra être déclenchée par un humain (ou à l\u2019ouverture d\u2019une PR vers une base couverte).

---

## Revue GLM (branche glm/revue-mistral)
- Tour 1 → points corrigés 1, 2, 3 → commit `83a338373c0985445810452f16922e7b41fafb1c` (« Correction revue tour 1 : points 1 à 3 ») :
  1. (bloquant) `engine-core/.../OsmOpeningHoursTest.kt:11` : nom `24/7 is always open` → `24-7 is always open` (« / » interdit dans un nom JVM, bloquait compileTestKotlin) ;
  2. `app-ui/.../CloudAssistant.kt` (TrekTool) : `TrekFacts(days - 1, …)` et `if (near == null && n < days) withoutLodging++` (nuits = jours − 1, sans compter l'arrivée) ;
  3. `app-ui/.../AssistantRouteCards2027.kt` : fonction morte `routeDurationFr` supprimée (plus aucun appel).

---

## Revue GLM — résultat final
- Tour 2 (commit revue `d2dbbecbf`) : verdict « VALIDÉ : prêt à intégrer » — `:engine-core:test` 65 tests 0 échec, `:app-ui:testDebugUnitTest` (Trek/CloudAssistant/AssistantRoute) 36 tests 0 échec, compilations BUILD SUCCESSFUL, `gate.py --strict` exit 0, corrections du tour 1 toutes vérifiées dans `83a338373`, aucun fichier hors liste.

TOUS LES LOTS TERMINÉS — VALIDÉ PAR GLM (commit ad9956882fe9c366c2c0be83e01d7f0bb0827248)
