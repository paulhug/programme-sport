# Banc plateforme Work 2027

Ce banc prolonge le lot Android après `9f168bc`. Il ne construit aucune APK et ne modifie ni
version, signature, graphe de production ni branche Claude. [Mandat](../../docs/WORK-PLATFORM-2027.md),
[contrats](../../docs/contracts/WORK-PLATFORM-2027.md), [preuve](../../docs/PLATFORM-2027-VALIDATION.md).

## Environnement réellement utilisé

Gradle 9.6.0, JDK 17 pour Gradle/compilation, JDK 21 pour les tests Android via
`SPORT_TEST_JAVA_HOME`, SDK Android 37.0, build-tools 36.0.0. Versions, verrous et vérification
stricte des dépendances du dépôt conservés. `tools/restore_android_toolchain.py` restaure les
outils épinglés si nécessaire ; un cache déjà présent permet `--offline`. Aucune clé de
signature n'est nécessaire. Aucun stub n'est présenté comme SDK Samsung.

Le transport Git natif peut manquer d'authentification dans Work. Vérifier alors les deux refs
et leurs objets via la connexion GitHub autorisée ; préserver le checkout et les commits
locaux. Cet incident ne justifie ni CI de récupération, ni APK, ni demande de secret.

## Tests du produit

Depuis la racine, avec les JDK/SDK configurés :

```sh
./gradlew --dependency-verification=strict :domain-model:test --tests '*HumanDurationTest'
./gradlew --dependency-verification=strict :engine-core:test \
  --tests '*AssistantViewportPolicyTest' --tests '*AssistantPrivacyPolicyTest' \
  --tests '*RouteWaypointEditsTest' --tests '*RouteMathTest' --tests '*RouteTerrainTest' \
  --tests '*RouteItineraryTest' --tests '*TeachingTimerTest'
./gradlew --dependency-verification=strict :data-local:testDebugUnitTest \
  --tests '*EncryptedArchiveTest' --tests '*ReviewedHealthPagesTest'
./gradlew --dependency-verification=strict :connectors:testDebugUnitTest --tests '*RouteOrderedServiceTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest \
  --tests '*HealthWindowPrivacy*Test' --tests '*AssistantThreadPlatformTest' \
  --tests '*AssistantViewportStoreTest' --tests '*NativeMapGestureHostTest' \
  --tests '*MapGestureTest' --tests '*RouteWaypointsDragTest' --tests '*RouteItineraryJourneyTest' \
  --tests '*HealthPlatformPerformanceTest' \
  --tests '*EnduranceReviewV2JourneyTest' --tests '*AppLockJourneyTest' --tests '*SecurityIntegrationTest'
```

Les XML JUnit sous `*/build/test-results/` donnent les résultats, pas le nombre de classes
compilées. Une compilation de tous les tests ne signifie pas leur exécution. Les sorties du
benchmark Santé sont sous `app-ui/build/reports/platform-2027/` ; données exclusivement
synthétiques, SQLite Framework sous Robolectric. Aucun temps SQLCipher/Galaxy déduit de ce banc.
Les parcours `HealthMetricV2JourneyTest`/`HealthMetricAggregationJourneyTest` vivent sous
`src/samsungTest` et exigent l'AAR Samsung officiel : ils ne font pas partie de la sélection
locale sans SDK. Ne pas compter un filtre sans classe correspondante comme un test exécuté.
`HealthLegacyReadOracle` conserve l'ancien lecteur comme référence de résultat, pas comme
chemin de production. Le test MapLibre de secours et le dispatch View native restent deux
preuves distinctes : aucun ne mesure le GPU physique.

## Snapshot Claude exact, hors produit

Préparer séparément les cinq modules du commit **`a6354641e9225fc9033b9c8be5e9d216709b539c`** :
`anatomy-v2`, `exercise-visual-2027`, `map-v2`, `navigation-v2`, `route-safety-v2`.
Le manifeste contient les 85 blobs source/test/ressource/config lus sur ce SHA. Le script init
vérifie leurs hash Git avant de compiler. Ne pas remplacer ce snapshot par le HEAD mouvant.

```sh
./gradlew --dependency-verification=strict \
  -I tools/platform-2027/claude-probe.init.gradle \
  -DclaudeSnapshot=/absolute/path/to/claude-a635 \
  -DclaudeProbeSha=a6354641e9225fc9033b9c8be5e9d216709b539c \
  :anatomy-v2:test :exercise-visual-2027:test :map-v2:test :navigation-v2:test :route-safety-v2:test \
  :app-ui:testDebugUnitTest --tests '*Claude*ProbeTest' --tests '*ClaudeExplorerAndroidBoundaryTest'
```

`--tests` peut filtrer aussi les suites JVM de cette commande : pour exécuter les cinq modules
entiers, lancer leurs cinq tâches **séparément sans filtre**, avec les mêmes options init/SHA.
Le script apporte explicitement `testRuntimeOnly(:content)` au guide a635 ; dépendance absente
upstream pour `base-fr.json`. Il ajoute les adaptateurs uniquement au source-set de test Android.

Le replay Canvas/Skia teste toutes les opérations de géométrie, thèmes et ressources ; labels,
TalkBack, mise en page Compose, frame pacing, gestures MapLibre natifs et capture Samsung restent
à mesurer dans le produit/appareil. Le filtre PRIMARY du guide a635 change le hit-test mais pas
les opérations peintes : constat conservé, aucune correction créative parallèle faite chez Work.

Les événements natifs non finis sont rejetés par `ClaudeExplorerAndroidBoundary` avant le reducer.
La prescription/charge/tempo viennent toujours des faits du moteur Work, jamais du guide générique.
Le guide synthétique non relu couvre un exercice ; les visuels cinq, pas le catalogue entier.

## Checkpoint et prochaine intégration

Les preuves synthétiques sélectionnées, décomptes et limites sont dans
`docs/evidence/platform-2027/`. GitHub sauvegarde le checkpoint, pas une session temporaire.
Lors d'un transfert par objets GitHub, les commits locaux originaux restent sur une ref
`recovery/work-platform-2027-20261008` ; l'arbre consolidé distant et local doit être identique.
À toute reprise : vérifier Work/Claude et le lot local, relire les nouveaux rapports/code/previews,
puis adapter le banc et les raccords. L'intégration produit sélective et le gate final attendent
un ensemble Experience réellement consolidé ; Run57 reste la dernière APK de recette.

## Lot n°2 depuis fa68e0a : sélection bornée

```sh
./gradlew --dependency-verification=strict --offline :engine-core:test \
  --tests '*AssistantViewportPolicyTest' --tests '*AssistantPrivacyPolicyTest' --tests '*RouteWaypointEditsTest'
./gradlew --dependency-verification=strict --offline :connectors:testDebugUnitTest --tests '*RouteOrderedServiceTest'
./gradlew --dependency-verification=strict --offline :app-ui:testDebugUnitTest \
  --tests '*AssistantLifecyclePlatformTest' --tests '*AssistantActivityRecreationTest' \
  --tests '*AssistantThreadPlatformTest' --tests '*AssistantViewportStoreTest' \
  --tests '*AssistantContextV2JourneyTest' --tests '*HealthWindowPrivacy*Test' \
  --tests '*PrivacySurfaceLifecycleTest' --tests '*AppLockJourneyTest' \
  --tests '*RouteItineraryJourneyTest' --tests '*RouteProfileInspectionTest' \
  --tests '*NativeMapGestureHostTest' --tests '*HealthMixedArchiveStressTest'
```

Exécuter les builds **séquentiellement** dans ce runtime : un lancement concurrent a rencontré
le verrou du cache journal Gradle. Les sorties du nouveau stress sont dans
`app-ui/build/reports/platform-2027-lot2/health-mixed-stress.json`, copie dans
`docs/evidence/platform-2027-lot2/`. Fixture déterministe synthétique, schema/lecteur réels,
préparation froide et lectures chaudes séparées, trois échantillons de tableau par lecteur,
agrégation fine unique. Les allocations JVM approximatives incluent le banc ; pas une mesure
heap Android. Index heads_revision expérimenté **uniquement** dans cette base de test,
aucune migration production. SQLCipher Android JNI non exécutable proprement ici, pas de temps déduit.

ActivityScenario.recreate + ressources paysage = rotation/recréation **simulées Robolectric** ;
StateRestorationTester = restauration Compose ; aucune vraie mort de processus ni Galaxy.
Les XML choisis sont dédupliqués par suite : le rapport du stress/rotation final remplace
les précédents, jamais additionné. Les preuves du lot 1/Claude ne sont pas recomptées comme
nouvelles. [Rapport et limites lot 2](../../docs/PLATFORM-2027-LOT2-VALIDATION.md).

## Nouveau checkpoint Claude observé pendant le lot 2

`98708d2606afeece9120f73c315be4712c729eab` : snapshot exact hors produit, manifeste 89 blobs
`claude-98708d2-manifest.json`. Compiler/tester seulement Exercise et sa dépendance Anatomy :

```sh
./gradlew --dependency-verification=strict --offline \
  -I tools/platform-2027/claude-probe.init.gradle \
  -DclaudeSnapshot=/absolute/path/to/claude-98708d2 \
  -DclaudeProbeSha=98708d2606afeece9120f73c315be4712c729eab \
  -DclaudeManifest=tools/platform-2027/claude-98708d2-manifest.json \
  -DclaudeModules=anatomy-v2,exercise-visual-2027 :exercise-visual-2027:test
```

Puis avec les mêmes options, tâche `:app-ui:testDebugUnitTest`, filtres
`--tests '*ClaudeAnatomyAndroidProbeTest.exerciseAndGuideResourcesReplayOnAndroidAndRolePaintGapIsMeasured'`
et `--tests '*ClaudeExplorerAndroidBoundaryTest'`. Les 24 tests du module et les 2 probes sont
séparés. Aucune injection de catalogue pour 987 : corrigée upstream. Replay des cinq guides,
PRIMARY réellement peint et mouvement réduit vérifiés ; labels/TalkBack/Compose/Galaxy toujours
hors preuve. Le manifeste a635 et son adaptation restent pour reproduire le premier lot.
