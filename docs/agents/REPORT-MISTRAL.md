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
