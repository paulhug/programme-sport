# L-CL-09 — preuves Android (Gradle et Robolectric), 13 octobre 2026

Exécutées par Claude dans un conteneur Linux, sur `claude/youthful-faraday-jfif52` au commit `9ac41cd5` (code) ; cette
documentation est publiée plus tard sur la même branche. Niveau : **compilation Gradle Android et Robolectric**. Pas
d'émulateur, pas d'instrumentation, pas de Galaxy, pas de TalkBack réel.

## Environnement et préconditions

| Élément | Valeur |
| --- | --- |
| Gradle | wrapper du dépôt (9.6.0), `--no-daemon` |
| AGP / Kotlin | 9.4.0 / 2.4.20 (versions du dépôt) |
| SDK Android | `platforms;android-37.0`, `build-tools;37.0.0` (36.0.0 installé par AGP), `local.properties` non versionné |
| JDK | 21 pour Gradle ; **toolchain 17 obligatoire** pour `engine-core` (passer `-Porg.gradle.java.installations.paths=<jdk17>`) |
| Robolectric | 4.17 ; images `android-all-instrumented` 14 (`@Config(sdk = [34])`), 15 et 16 (classes sans `@Config`) |
| Samsung | sans AAR Samsung (`src/withoutSamsung`) ; `samsungTest` non compilé |

Maven Central répondait 429 dans ce conteneur. Contournement local, **hors dépôt** : un init script Gradle qui remplace
`repo.maven.apache.org` par le miroir `maven-central.storage-download.googleapis.com`, et les images Robolectric
déposées à la main dans `~/.m2/repository/org/robolectric/android-all-instrumented/<version>/`. Un environnement avec
Maven Central accessible n'en a pas besoin.

## Commandes

```
./gradlew --no-daemon -Porg.gradle.java.installations.paths=<jdk17> :app-ui:compileDebugKotlin
./gradlew --no-daemon -Porg.gradle.java.installations.paths=<jdk17> :app-ui:testDebugUnitTest \
  --tests '*ExerciseAnatomyFigure2027Test' --tests '*Pedagogy2027JourneyTest' --tests '*States2027JourneyTest' \
  --tests '*OutdoorRoute2027JourneyTest' --tests '*Training2027JourneyTest' --tests '*HealthHistory2027JourneyTest' \
  --tests '*AssistantSessionTest'
./gradlew --no-daemon -Porg.gradle.java.installations.paths=<jdk17> --continue :app-ui:testDebugUnitTest :experience-2027:test
```

## Résultats

| Niveau | Résultat |
| --- | --- |
| `:app-ui:compileDebugKotlin` à `d80e8c4f` (avant correctif) | **échec** : 2 erreurs dans `MainActivity.kt:532` (lambda finale liée à `modifier`) ; après la première correction, plantage IR du compilateur sur `AssistantSession.kt` (lambda `suspend` en valeur par défaut) |
| `:app-ui:compileDebugKotlin` à `9ac41cd5` | **réussi**, `ExerciseAnatomyFigure2027.kt` compris |
| Robolectric ciblé Experience (`robolectric/`) | **51 / 51** : carte R22 3, pédagogie 8, reçus 4, sortie Outdoor 10, séance 13, historique Santé 2, Assistant 8, plus `AppLockJourneyTest` 3 |
| `:experience-2027:test` | **166 / 166** |
| `:app-ui:testDebugUnitTest` complet (`app-ui-full-run.tsv`) | **654 / 714** ; un échec est d'infrastructure (`AppLockJourneyTest`, image SDK 35 absente), puis 3 / 3 au second passage : **59 échecs réels sur 716** |
| Banc JVM `tools/v2/harness.sh test` | 349 / 349 |
| Banc desktop `compose-check.sh journeys` | 59 / 59 |

## Les 59 échecs de la suite complète `app-ui`

Aucun dans les classes de test Experience 2027 ni dans celles des lots L-CL-04 à L-CL-09. Deux familles :

1. **55 parcours anciens de bout en bout** (`UiJourneyTest` 17, `LiveEditJourneyTest` 9, `FeatureDiscoveryJourneyTest` 4,
   `NavigationRoutesTest` 3, `PlanningJourneyTest` 3, `CalibrationJourneyTest` 3, `PerformanceReviewJourneyTest` 3,
   `EquipmentRangeJourneyTest` 3, `CoachJourneyTest` 2, `RunningProgramsJourneyTest` 2, `BenchmarkJourneyTest` 2,
   `AssistantSavedObjectsJourneyTest`, `ProductChartGapsTest`, `AuditResetIntegrationTest`, `RunningBenchmarkJourneyTest`).
   Ils pilotent `MainActivity` et cherchent des textes, des conteneurs défilants ou des étiquettes des écrans 0.46
   (« Voir la séance complète », accroches des anciens hubs). C'est l'écart déjà enregistré dans `KNOWN_ISSUES.md`
   (workflow `37846584822` sur `125f1e0` : attentes qui cherchent l'ancien Today). Ces tests de présentation sont
   réécrivables ; la convergence de `MainActivity` et des parcours d'intégration revient à Cursor, dont l'assemblage
   diffère de cette branche.
2. **4 comparaisons de journal** (`SecurityIntegrationTest` 1, `EncryptedBackupIntegrationTest` 2,
   `DiagnosticsJourneyTest` 1). Le journal « après » contient deux entrées `editorial_shown` (semaine `2026-W42`,
   emplacement `WEEK_TITLE`) en plus de l'activité attendue. Elles sont écrites par l'affichage de l'éditorial durable
   d'Aujourd'hui (adopté par Claude), pas par l'action testée (fichier rejeté, mauvais mot de passe, rapport de
   diagnostic). Lecture de Claude, **non vérifiée par l'audit** : l'assertion ne distingue pas ces écritures
   d'affichage. Claude ne réécrit pas une assertion de sécurité ; décision à Mistral Audit et Cursor (exclure les
   `editorial_shown` de la comparaison, ou figer l'éditorial avant l'instantané « avant »).

## Fichiers

- `robolectric/` : rapports JUnit des classes ciblées (exécution complète, et second passage pour `AppLockJourneyTest`).
- `app-ui-full-run.tsv` : tests et échecs par classe de la suite complète `app-ui`.
