# Lot B — premier lot d’illustrations L-CL-17

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/ux-illustrations-cl17-bf5f`.
Base Samsung au départ du lot : `a5a76cb7aa08a742210f523f4a6c67ee5b288213` (lot A admis).
Source Claude : `cdcdf5969f621c554570f329d969e3bed6a01fc1` (L-CL-17), ancêtre de `5bc0cac4b212bef1cfb6af08f04346f102efbe78`.
Code de ce lot : `1064f5ca72bc3aa8f278a45af075741c92583fbc`.
Pas de fusion de la branche Claude. Outdoor n’est pas touché.

## Mission

Admettre le premier lot de planches redessinées avec le personnage 2027, seulement là où la conversion est valide. Les huit conversions écartées gardent l’ancienne planche. Les cinq guides restent prioritaires. Aucune pédagogie ajoutée.

## Fichiers repris de Claude

- `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/SketchRig2027.kt` — fichier entier.
- `exercise-visual-2027/src/test/kotlin/com/programmesport/visual/SketchRig2027Test.kt` — fichier entier.
- `app-ui/src/main/kotlin/com/programmesport/adaptive/SketchFigure2027.kt` — fichier entier, dont `REVIEWED_OUT`.
- `app-ui/src/test/kotlin/com/programmesport/adaptive/SketchFigure2027JourneyTest.kt` — fichier entier.
- `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md` et `docs/evidence/claude-l-cl-17/README.md`.

Hunks appliqués sur les fichiers Samsung, pas les fichiers entiers :

- `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/Equipment2027.kt` — `wall`.
- `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/ExerciseVisual2027.kt` — `primaryNamesFr`, `roleOf` interne.
- `app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt` — `SketchCard(sketch, id, nom)`, vignette, `SketchDrawing` interne.

Le test de captures `ExperienceCaptures2027Test` n’existe pas sur Samsung. Il n’a pas été importé : il entraînerait le banc de captures de Claude, dont des parcours hors de ce lot. Les PNG ne sont pas versionnés.

## Adaptations Android

Aucune. Les signatures Samsung de `SketchCard` et `ExerciseSketchPreview` acceptent le hunk tel quel. Un guide (`ExplorerGuides.has`) reste dessiné par `ExerciseExplorer2027` et `GuideThumbnail2027` avant la figure de planche. `pushup` peut être convertible, mais l’écran garde son guide.

## Contrats raccordés

- Converti : décor sol, tapis ou mur, au moins deux images distinctes, aucun appareil propre à une image, posture debout, face au sol ou dos au sol, et hors `REVIEWED_OUT`.
- Écartés, planche d’origine : `side_plank`, `thoracic`, `hip90`, `hollow_rock`, `bridge`, `burpee`, `burpee_step`, `reverse_crunch`.
- Tête en bas, assis au sol, vue de face et rotation hors du plan de profil : non convertis par `SketchRig2027`.
- Échec de calcul : repli sur la planche d’origine, pas sur une autre pose.
- Dos au sol déclaré dans `SUPINE`. `bridge`, `hollow_rock` et `reverse_crunch` y figurent mais sont écartés par `REVIEWED_OUT`.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :exercise-visual-2027:test \
  --tests com.programmesport.visual.SketchRig2027Test \
  --tests com.programmesport.visual.GuideThumbnailsTest
```

BUILD SUCCESSFUL. `SketchRig2027Test` 5 tests, 0 échec : os canoniques, pieds au sol, mains au mur, dos au sol au-dessus du sol, tête en bas non convertie, scène sans texte pédagogique ajouté. `GuideThumbnailsTest` 2 tests, 0 échec.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.SketchFigure2027JourneyTest \
  --tests com.programmesport.adaptive.GuideThumbnailAndroidTest
```

BUILD SUCCESSFUL. `SketchFigure2027JourneyTest` 3 tests, 0 échec (Robolectric SDK 34) : exactement 35 exercices, `wall_pushup` inclus, les huit écartés absents, fiche « Pompe au mur » en figure 2027 avec ses étapes, exercice hors lot encore « Athlète violet ». `GuideThumbnailAndroidTest` 1 test, 0 échec.

## Tests non exécutés

Suite complète, instrumentation, émulateur, ART, CI, APK, Galaxy. Relecture professionnelle des 35 figures non exécutée. Captures PNG non régénérées. Les tests de contact portent sur des poses synthétiques du gréement, pas sur un avis anatomique humain.

## État

Lot B qualifié sur les tests ciblés. Admis ensuite sur Samsung par avance rapide du commit de publication. Lot C (coque Outdoor) et lot D (contrat de séance) restent à part. Le moteur géographique et le moteur sportif ne sont pas modifiés.

## Prochaine action

Préparer la coque Outdoor L-CL-14 sur une branche isolée, avec la carte MapLibre réelle, puis le contrat entre `SessionSwitch2027` et `SessionOnDemand` sans admettre le moteur.
