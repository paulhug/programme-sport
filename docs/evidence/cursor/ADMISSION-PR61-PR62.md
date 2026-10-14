# Admission PR #61 et #62 — checkpoint Cursor

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche autorisée `chatgpt/samsung-health-android-043`.

Code qualifié et déjà publié : `3b43c48f62528a20c089274c0d007217730b213f`.
Ce fichier est la preuve documentaire du lot. Le SHA du commit qui l’ajoute est celui de la PR d’admission.

## Mission et périmètre

Admettre et consolider, sur Samsung uniquement :

- PR #61, diagnostic d’itinéraire (second essai HTTP 408/5xx, 429, cache, orientations non demandées).
- PR #62, distinction lecture aboutie, tentative, aperçu et confirmation.

Base distante vérifiée avant intégration : `e51c1abdb7b02d072f2e46a1480a1251825ddc00`.
`main` non touché. Aucune branche d’un autre agent. Aucune APK, signature, secret, permission sensible ni schéma SQL.

## Produit

Les deux PR partaient de `e51c1abd`, sans fichier commun.

- `0c86c887a2700c66b44e0c84cbf51d1376a0fd53` — PR #61, avancée telle quelle.
- `940679b3835239ef923bbae7f59f1d90e2275f75` — PR #62, intégrée par `fadf4c79`.
- `3b43c48f62528a20c089274c0d007217730b213f` — ajustement d’admission.

Ajustement : un 408 est réessayé une fois dans le même délai de 75 s ; un 429 au second essai n’ouvre pas de troisième appel et n’est pas mis en cache. Le journal déjà confirmé n’est plus marqué « en attente » s’il n’y a pas d’aperçu. Les anciennes valeurs `auto_last` et `hc_auto_last` (ISO d’une lecture) restent valables pour le délai de quinze minutes et ne sont plus affichées comme une confirmation. Seul un nouveau geste écrit le préfixe `confirmed:` dans la même clé. Ce n’est pas une migration de schéma.

Le service d’itinéraire n’est pas déclaré réparé. La synchronisation d’arrière-plan non plus.

## Fichiers

PR #61 : `connectors/src/main/kotlin/com/programmesport/RouteService.kt`, `connectors/src/test/kotlin/com/programmesport/MapHttpTest.kt`.

PR #62 : `HealthSync.kt`, `HealthSyncTest.kt`, `SamsungHealthDataEntry.kt`, `HealthConnectDataEntry.kt`, `HealthConnectScreen.kt`, `HealthAutoSettings.kt`, `HealthArchiveOverview.kt`, `HealthDataCoverageScreen.kt`, `HealthCoverageJourneyTest.kt`.

Admission : les mêmes fichiers santé, plus les tests `MapHttpTest` et `HealthSyncTest`. Aucun contrat nouveau. `MapNetworkPolicy` inchangé.

## Tests exécutés

Java Gradle 21, toolchain Java 17 (`/home/ubuntu/jdk-17`), `ANDROID_HOME=/home/ubuntu/android-sdk`, `SPORT_CI_TEST_MODE=diagnostic`. AAR Samsung 1.1.0 vérifié : SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :connectors:testDebugUnitTest \
  --tests com.programmesport.MapHttpTest \
  --tests com.programmesport.NetworkSecurityTest \
  :experience-2027:test \
  --tests com.programmesport.experience.health.HealthSyncTest
```

Résultat : `MapHttpTest` 12 tests, 0 échec ; `NetworkSecurityTest` 3 tests, 0 échec ; `HealthSyncTest` 5 tests, 0 échec. BUILD SUCCESSFUL.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  -PsamsungSdkAar=/tmp/samsung-sdk/samsung-health-data-api-1.1.0.aar \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.OutdoorDepartureRetentionTest \
  --tests com.programmesport.adaptive.MapLayersTest \
  --tests com.programmesport.adaptive.HealthCoverageJourneyTest
```

Résultat : départ PR #60, 4 tests, 0 échec ; tuiles PR #60, 5 tests, 0 échec ; couverture santé, 7 tests, 0 échec (Robolectric SDK 34, annotation du test). BUILD SUCCESSFUL.

## Tests non exécutés

- Suite complète `:app-ui:testDebugUnitTest`, `:connectors:testDebugUnitTest` hors filtres, instrumentation, émulateur, ART : hors du contrôle ciblé.
- Robolectric SDK 36 : non lancé. `HealthCoverageJourneyTest` est annoté SDK 34.
- CI GitHub, APK signée ou non signée : non lancées. La direction a interdit une nouvelle APK en attendant Sport Lab et l’UX.
- Recette physique Galaxy : aucun téléphone dans cet environnement.
- Sondes HTTP réelles vers IGN ou BRouter : non rejouées pendant cette admission.

## Anomalies et risques

- Un 408 ou 5xx qui se répète laisse l’itinéraire en échec après deux appels. Le second essai ne répare pas le service.
- Le pire délai local d’un appel est deux fois 75 s, plus l’intervalle minimum, sur le même verrou. La campagne s’arrête ensuite.
- Tant qu’un téléphone n’a pas confirmé avec cette version, son `auto_last` ancien reste une heure de lecture. L’écran le dit. Il ne faut pas le lire comme l’heure du geste.
- Le préfixe `confirmed:` est une valeur de réglage existant. Un client plus ancien qui ferait `Instant.parse` sur cette chaîne échouerait. Cette branche est le produit Samsung courant.

## État

Prêt sur Samsung : les deux corrections et l’ajustement d’admission, au SHA `3b43c48f62528a20c089274c0d007217730b213f`. PR #61 et #62 sont indiquées fusionnées par GitHub.

À vérifier sur Galaxy : second essai réel d’une boucle, orientations non demandées, ancien `auto_last` dans les quinze minutes, archive déjà confirmée qui ne disparaît pas, netteté des tuiles et départ retenu de la PR #60.

Bloqué volontairement : prochaine grande bêta, en attente des livraisons Sport Lab et UX. Pas d’APK.

## Dépendances

Aucune modification attendue d’un autre agent pour ce lot. La bêta suivante dépend de Sport Lab et de l’UX. Work reste l’intégrateur Android du produit ; ce lot est déjà sur sa branche Samsung.

## Prochaine action

Recette physique Galaxy des deux réserves ci-dessus, sans déclarer le routage ni la synchro d’arrière-plan réparés. Ne pas assembler d’APK avant les livraisons Sport Lab et UX.
