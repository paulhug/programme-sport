# Note Code / Codex — branchement L-CL-34

Branche ressources : `grokbot/croquis-20261025`.
Fichier d'admission livré : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl34.json`
(empreinte chaînée à lcl33 : `3ba9f830890f6b73f83c99d12ec16de10e21f4595f422da91aa32ae7e2863f75`).

Grokbot **ne touche pas** `exercise-visual-2027/src/main/kotlin`. Pour que combat_shadow et swim_freestyle deviennent AUTHORED effectifs :

## 1. IllustrationReview2027.kt — CHAINED_ADMISSIONS

Ajouter en fin de liste :

```kotlin
"illustration-admissions-lcl34.json" to 2,
```

## 2. IllustrationReview2027.kt — ids hors snapshot historique

`combat_shadow` et `swim_freestyle` ne sont **pas** dans `illustration-review-2027.json` (ajouts catalogue via l'ancien `unillustrated-exercises-2027.json`). La garde actuelle :

```kotlin
entries[id]?.show in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY)
```

échoue pour un id absent. Étendre, par exemple :

```kotlin
val previous = entries[id]?.show
(previous in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY)) || previous == null
```

(uniquement pour les admissions chaînées ; conserver l'exigence AUTHORED + reasonFr + reviewed.)

## 3. IllustrationCoverage2027.kt — audit catalogue

`unillustrated-exercises-2027.json` est vidé (mandate Grokbot). Adapter `issues()` pour que les ids AUTHORED via `effectiveEntries` hors snapshot ne soient plus signalés « couverture graphique non déclarée », par ex. soustraire :

```kotlin
IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
```

du calcul `catalogueIds - historicalIds - declarations.keys`.

## 4. Tests

`AuthoredRenderLock2027Test` et `IllustrationCoverage2027Test` (src/test, livrés) passent déjà en mode « lcl34 en attente », et se resserrent seuls une fois les points 1–3 faits.

## Commandes de vérif (après branchement)

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
export ANDROID_HOME=/home/box/android-sdk
ONLY=exercise-visual-2027 tools/v2/harness.sh test
# ou Gradle :
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```
