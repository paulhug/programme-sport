# Journal : « fait » seulement si une confirmation est enregistrée

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/journal-confirmation-state-bf5f`.
Base Samsung vérifiée : `802f418132c798df0c358688d1fc136e9e803097` (code qualifié précédent `3b43c48f62528a20c089274c0d007217730b213f`).
Ce correctif n’est pas encore sur Samsung. Il attend le prochain lot consolidé.

## Mission

`HealthSync.scene()` marquait l’étape journal `DONE` dès que `waiting` était faux, donc « fait » dans `HealthSync2027.StepRow()`, sans confirmation enregistrée. Corriger cela sans changer la persistance, la confidentialité ni les contrats de synchro. Pas de gate complet. Pas d’APK.

## Produit

`SyncFacts.confirmedAt` est optionnel, défaut `null`. Il n’est pas stocké. L’hôte ne le déduit pas de `lastSuccess`.

- Confirmation fournie et aucun aperçu en attente : journal `DONE`, mot « fait ».
- Aperçu en attente : journal `WAITING`, mot « en attente », même si un historique confirmé est daté. Le fait nomme cette date et dit que rien de nouveau n’entre.
- Aucun `confirmedAt` : journal `UNSTATED`, mot « non indiqué ». Le texte dit que l’état du journal n’est pas connu, ou qu’une lecture n’a confirmé aucun import. Il ne dit pas que le journal est vide.

`SyncHubScreen` ne reçoit toujours pas ce fait : l’écran reste « non indiqué » tant qu’un lot ultérieur ne lui passe pas une confirmation déjà enregistrée.

## Fichiers

- `experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt`
- `experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncTest.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSync2027JourneyTest.kt`

Aucun schéma, aucune permission, aucune clé, aucun appel réseau.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`, `SPORT_CI_TEST_MODE=diagnostic`.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :experience-2027:test --tests com.programmesport.experience.health.HealthSyncTest
```

`HealthSyncTest` : 10 tests, 0 échec. BUILD SUCCESSFUL. Les cinq cas sont là : aucune confirmation connue, journal confirmé, lecture automatique sans import, aperçu en attente, historique ancien conservé.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  -PsamsungSdkAar=/tmp/samsung-sdk/samsung-health-data-api-1.1.0.aar \
  :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.HealthSync2027JourneyTest
```

`HealthSync2027JourneyTest` : 5 tests, 0 échec. BUILD SUCCESSFUL. Robolectric SDK 34. Le libellé d’accessibilité dit « Journal, non indiqué » sans confirmation, et « Journal, fait » seulement avec `confirmedAt`.

## Tests non exécutés

Suite complète app-ui ou experience-2027, instrumentation, émulateur, ART, CI, APK, Galaxy. SDK 36 non lancé. Le premier passage du test d’écran a échoué parce que `setContent` était appelé deux fois ; le test a été scindé, puis le second passage est vert. Cet échec de harnais n’est pas un échec du correctif.

## Risques

Sans `confirmedAt` branché sur une confirmation d’archive déjà lue, l’écran Samsung ne dira pas « fait » même si le journal contient des données. C’est voulu : mieux vaut « non indiqué » qu’une confirmation inventée. Le branchement appartient au prochain lot, à partir d’un fait déjà enregistré, pas d’une nouvelle lecture.

## État

Prêt à intégrer dans le prochain lot consolidé, via la PR de cette branche. Pas intégré à Samsung dans ce lot. Rien de bloqué techniquement. Aucune dépendance envers un autre agent pour relire ce correctif.

## Prochaine action

Au lot consolidé : reprendre cette PR, puis ne passer `confirmedAt` que depuis une confirmation déjà connue de l’hôte. Ne pas le déduire de `lastSuccess`. Ne pas assembler d’APK pour ce seul point.
