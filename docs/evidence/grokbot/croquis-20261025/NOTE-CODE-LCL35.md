# Note Code — L-CL-35 (guides étendus)

Livré par Grokbot sur `grokbot/croquis-20261025` (lot 2). **Ressources seulement** : pas de modification de `exercise-visual-2027/src/main/kotlin`.

## À brancher côté Code / Codex

1. **`Guides.IDS`** (`guide/Guides.kt`) : ajouter les 10 ids  
   `reverse_lunge`, `bar_row`, `strict_press`, `hip_thrust`, `bar_rdl`,  
   `front_plank`, `dips`, `leg_press`, `lat_pulldown`, `goblet_squat`.
2. **`GuideThumbnails.CHOICES`** (et toute table d’aperçu) : entrées pour ces 10.
3. **`ExerciseMotions`** : aujourd’hui seuls `bench`, `pullup`, `back_squat`, `pushup`, `deadlift` ont un motion.  
   Les tests `theDrawingObeysItsOwnCues` / `everyDeclaredFaultIsDrawable` échoueront pour les nouveaux ids **tant que** les motions manquent.  
   Les 10 guides livrés n’utilisent **aucune** `FaultKind` (fautes texte seul) pour ne pas bloquer dès le branchement IDS ; les contrôles `RigCheck` sont absents (optionnels).
4. Chaîne d’admission illustrations : L-CL-35 ne ajoute **pas** de pose `AUTHORED` ; c’est un pack **guides**. Pas de fichier `illustration-admissions-lcl35.json` pose à chaîner (évite une entrée vide dans `CHAINED_ADMISSIONS`).

## Test livré (src/test autorisé)

`ExtendedGuidesLot35DiskTest` charge les JSON depuis `/guides/*.json` **sans** passer par `Guides.IDS`, et vérifie parse, complétude `GuideTopic`, anatomie, catalogue, signaux STOP.

```bash
export JAVA_HOME=/home/box/tools/jdk21
export SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
export ANDROID_HOME=/home/box/android-sdk
tools/v2/harness.sh test --tests com.programmesport.visual.guide.ExtendedGuidesLot35DiskTest
# ou Gradle :
./gradlew :exercise-visual-2027:test --tests com.programmesport.visual.guide.ExtendedGuidesLot35DiskTest --dependency-verification=strict
```

## Non-revendication

Provenance `SYNTHESIS_UNREVIEWED` sur chaque guide. Aucun dessin ni texte présenté comme relu par un professionnel.
