# Reçu de qualification Grok : PR #99 @ 22b3f3ab

- **SHA testé** : `22b3f3ab9fe45b0ef941572e1017f4748850c5ef` (`codex/integration-sport51-g51-lcl24-20261018`), sur un checkout propre et non modifié, vérifié par le script.
- **Branche Grok** : `grok/qualif-codex-pr99-22b3f3ab`, avec un seul correctif de test (53a675ec). PR brouillon : #101.
- **Date** : 18/10/2026, après-midi (heure de Paris).
- **Environnement** : box Grok Linux x86_64, JDK Temurin 17.0.20.1, `SPORT_TEST_JAVA_HOME` en JDK 21 pour Robolectric SDK 36, Gradle 9.6.0 (wrapper). Aucune version ni métadonnée de vérification modifiée. Aucun APK utilisateur, aucune signature, aucune Release.
- **Commande** : `bash tools/qualify_codex_pr99.sh 22b3f3ab9fe45b0ef941572e1017f4748850c5ef`, avec `--dependency-verification=strict --no-daemon --no-build-cache --max-workers=2`.

## Résultats sur 22b3f3ab non modifié (`script-22b3f3ab/`)
| Lot | Sortie | Tests |
|---|---|---|
| `check_lcl24_admission.py` | OK | snapshot 80/5/40/76, 63 fichiers identiques |
| `check_illustration_coverage.py` | OK | 202 exercices, 201 entrées admises, 1 absence déclarée (`swim_freestyle`) |
| unittest `test_illustration_coverage.py` | OK | 7/7 |
| c1 `:engine-core:test` | BUILD SUCCESSFUL | 54/54 |
| c2 `:exercise-visual-2027:test` | BUILD SUCCESSFUL | 9/9 (Register 3, Coverage 5, RenderLock 1) |
| c3 `:connectors:testDebugUnitTest` | BUILD SUCCESSFUL | 5/5 |
| c4 `compileDebugKotlin` + `compileDebugUnitTestKotlin` + `compileDebugAndroidTestKotlin` | BUILD SUCCESSFUL | compilation seulement |
| c5 `:app-ui:testDebugUnitTest` (10 classes) | **BUILD FAILED** | **54/55** |

Échec : `ExerciseIllustration2027JourneyTest.swimmingRemainsReadableWithoutClaimingAVisualReview`. `onNodeWithText(setup)` trouve 2 nœuds : le repère « S'installer » de `LearningPath` (étape Découverte, présent pour tout exercice) et la fiche (`exercise-sheet-setup`). C'est un défaut du test ; le produit est conforme.

## Après le correctif de test 53a675ec (`correctif/`)
- c5 relancé en entier, avec les mêmes options : BUILD SUCCESSFUL, **55/55**, dont ExerciseIllustration2027JourneyTest 11/11.
- c1 à c4 ne dépendent pas de ce fichier de test et n'ont pas été relancés.

## Exécuté et compilé seulement
- **Exécutés** : 123 tests JVM et Robolectric (54 + 9 + 5 + 55), plus 7 tests Python et 2 contrôles.
- **Compilés seulement** : les sources `androidTest` (c4).
- **Pas d'instrumentation relancée** : 22b3f3ab ne change ni `app-ui/src/androidTest`, ni `OutdoorRecordingService`, ni `EncryptedOutingPersistence`, ni `tools/grok-instrumented` par rapport à a29b368f. Cette version-là a été exécutée sur l'émulateur grok-ps34 (AOSP API 34, TCG) dans #98. Pas de Galaxy physique.
