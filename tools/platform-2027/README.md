# Banc plateforme Work 2027

## Lot autonome pendant l’activité Claude

Sélection Work uniquement, sans overlay ni gate. Depuis un environnement Android/JDK configuré :

```sh
python tools/platform-2027/work_probe_plan.py health reopen map privacy
python tools/platform-2027/work_probe_plan.py health --measure-health --json
```

Le planner **imprime** argv/commande ; il ne lance rien. Choisir les groupes concernés et copier
la commande pour Gradle. La mesure des pages fines/heads est sur demande explicite ; jamais le
benchmark lot2/ancien tableau de bord ni les probes Claude. Sérialiser les builds. Le lancement
preuve de ce lot utilise les quatre groupes avec `--measure-health`, 27 exécutions SDK34/36.
[Résultats et limites](../../docs/PLATFORM-2027-AUTONOMOUS.md), petites preuves sous `evidence/autonomous-*`.
Références temporaires XML/rapports du lancement courant seulement ; pas d’addition des runs.

## Diagnostic pendant la pause Claude

Le [workflow Claude 37846584822](https://github.com/paulhug/programme-sport/actions/runs/37846584822)
est rouge sur `125f1e0` : attentes initiales Today périmées et ZIP historique illisible.
[Rapport court et limites](../../docs/PLATFORM-2027-CLAUDE-PAUSE.md).
Ne pas le relancer pour obtenir ses logs ; attendre sa fin puis lire le job `113548865487`.

Pour la preuve après correction, reprendre les options de snapshot/overlay **125f1e0**
documentées plus bas, tâche `:app-ui:testDebugUnitTest`, uniquement ces filtres :

```sh
--tests '*NavigationRoutesTest.the bottom bar opens Today' \
--tests '*NavigationRoutesTest.the sync hub actually opens the file import' \
--tests '*UiJourneyTest.assistantConversationDoesNotBlockScreenshots*' \
--tests '*AppLockJourneyTest.BackgroundHidesAllSessionUiAndUnlockRestoresUnvalidatedDraft*' \
--tests '*PlanningJourneyTest.committedInventoryChangeIsCheckedBeforeTheUiReceivesIt'
```

Puis, séparément sans options Claude/overlay, vérifier la même sélection sur Work.
Les XML précédents persistent parfois : ne collecter que les suites/méthodes de la sélection
dont le timestamp appartient au lancement courant. Pas de gate complet, de bench
Editorial/Santé supplémentaire ni d'APK ; cette sélection ne certifie pas Lint.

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

## Lot n°3 : réalignement plus rapide

1. `git fetch`, refs réelles Work/Claude, workspace conservé, puis lecture des nouveaux commits.
   Si auth native absente : refs et objets Git commit/arbre récursif via GitHub autorisé. Sauver
   les JSON **complets**, non tronqués ; `--commit-json` est le Git commit avec `tree.sha`.
2. Comparer la dernière baseline vérifiée à un **SHA complet**, jamais à une branche mouvante :

```sh
python tools/platform-2027/claude_compat.py \
  --previous tools/platform-2027/claude-125f1e0-manifest.json \
  --head FULL_VERIFIED_CLAUDE_SHA \
  --manifest-output /absolute/path/to/new-manifest.json
```

Pour la connexion GitHub, ajouter `--tree-json /path/full-tree.json --commit-json /path/git-commit.json`.
Après lecture/download des seuls blobs exacts, ajouter `--snapshot /path/immutable-snapshot`
pour vérifier tous les inputs. Le planner imprime tâches et contrats, **ne lance rien**.
Sept modules connus + quatre sources Today/configs ; changement de contrat seul = lecture, pas relance automatique du code.
Un nouveau module Experience hors liste exige la revue manuelle des commits/build/contracts.
Les manifests anciens n'inventorient pas les contrats : « newly observed » ne veut pas dire
que tous ces contrats ont changé. La baseline 125f1e0 comporte les 21 contrats textuels.

3. Lire les contrats signalés, puis compiler/tester seulement la frontière concernée. Les
   modules JVM se testent séparément **sans `--tests`**. Les probes Android ont leurs filtres.
   Gradle local sérialisé, pas deux builds partageant les caches en parallèle. Aucun gate/CI/APK.

Snapshot au début du lot `be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39`, 130 blobs ; sur ce delta,
Editorial seul est nouveau. Exemple Editorial, options init identiques pour les deux commandes :

```sh
./gradlew --dependency-verification=strict --offline \
  -I tools/platform-2027/claude-probe.init.gradle \
  -DclaudeSnapshot=/absolute/path/to/claude-be496c8 \
  -DclaudeProbeSha=be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39 \
  -DclaudeManifest=tools/platform-2027/claude-be496c8-manifest.json \
  -DclaudeModules=editorial-2027 :editorial-2027:test
./gradlew --dependency-verification=strict --offline \
  -I tools/platform-2027/claude-probe.init.gradle \
  -DclaudeSnapshot=/absolute/path/to/claude-be496c8 \
  -DclaudeProbeSha=be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39 \
  -DclaudeManifest=tools/platform-2027/claude-be496c8-manifest.json \
  -DclaudeModules=editorial-2027 :app-ui:testDebugUnitTest --tests '*ClaudeEditorial*Test'
```

Le mandat lot 3 approfondit aussi le budget renderer inchangé : mêmes options, modules
`anatomy-v2,exercise-visual-2027`, tâche Android avec `--tests '*ClaudeRendererBudgetTest'`
et `--tests '*ClaudeExplorerAndroidBoundaryTest'`. 134 scènes, CSV et mesures JVM/Canvas CPU ;
aucune promesse GPU/frames Galaxy. Le manifeste a635 garde ses cinq modules par défaut :
l'init déduit les modules présents du manifeste, pas d'un futur snapshot plus riche.

Sélection reprise/persistance :

```sh
./gradlew --dependency-verification=strict --offline :engine-core:test \
  --tests '*EditorialUserDataTest' --tests '*DataInventoryTest'
./gradlew --dependency-verification=strict --offline :app-ui:testDebugUnitTest \
  --tests '*EditorialPersistenceTest' --tests '*ColdRepositoryRecoveryTest' \
  --tests '*HealthPortableRoundTripTest' \
  --tests '*UpgradeTest.versionSeventeenKeepsConversationAndBuildsPortableMetadata' \
  --tests '*AssistantActivityRecreationTest' --tests '*RouteItineraryJourneyTest'
python tools/platform-2027/test_claude_compat.py
```

[Preuves et limites](../../docs/PLATFORM-2027-LOT3-VALIDATION.md),
[contrat](../../docs/contracts/WORK-EDITORIAL-PERSISTENCE-2027.md). Pas de fixture ajoutée au
corpus réel. Pas de benchmark Santé du lot 2 relancé. Nouveau Repository ≠ processus Android tué.

### Nouveau Today 125f1e0 : compiler sans fusionner

Snapshot final `125f1e0c970a0e7105e26ba723cdece47fa11ed1`, 147 blobs vérifiés.
Delta depuis be496 : module Experience + Today/NativeDrawOps/store provisoire, sources des
six modules précédents inchangées. Le planner distingue compilation de dépendances et tests
du module nouveau ; pas de relance du stress Editorial ou des 134 scènes pour ce delta.

```sh
python tools/platform-2027/claude_android_overlay.py \
  --snapshot /absolute/path/to/claude-125f1e0 \
  --manifest tools/platform-2027/claude-125f1e0-manifest.json \
  --output /external/new-today-main
```

Le preparer copie main Work vers un répertoire **neuf hors checkout** et superpose quatre
fichiers Claude vérifiés, jamais les sources originales Work. Init/SHA/manifest/snapshot du
probe pointent alors sur 125f1e0 ; modules `anatomy-v2,editorial-2027,experience-2027`.
Lancer `:experience-2027:test` sans filtre : 14 cas purs. Pour la frontière Android, ajouter
`-I tools/platform-2027/claude-compose-overlay.init.gradle -DclaudeAndroidOverlay=/external/new-today-main` :
tâche `:app-ui:compileDebugKotlin`, puis `:app-ui:testDebugUnitTest --tests '*ClaudeTodayAndroidBoundaryProbeTest'`.
Ces commandes ne fusionnent rien et ne produisent aucune APK. Elles ne valident pas l'UI
complète Claude. Le nouveau renderer exact reçoit une probe deux thèmes ; le budget antérieur
garde sa provenance au SHA des mêmes modules créatifs. Pas de garde dimensions/bounds non finis
dans NativeDrawOps actuellement ; les événements explorateur finis sont une autre frontière.

Le store concret intérimaire et ses appels main ne sont pas remplacés par notre adapter dans
ce compile-probe. [Raccords encore requis](../../docs/contracts/WORK-EDITORIAL-PERSISTENCE-2027.md).

### Relais plateforme préparés, base Work 1e10499

Profil distinct de la preuve exacte précédente : bindings Android + patch plateforme relu sur
Today/NativeDrawOps, **sans merge**. [Inventaire/cutover/limites](../../docs/PLATFORM-2027-CLAUDE-RELAYS.md).
Préparer un répertoire neuf ; le vérificateur refuse un autre SHA, un patch hors des deux fichiers,
un binding modifié, une copie Work périmée ou du Kotlin supplémentaire.

```sh
python tools/platform-2027/claude_relays_overlay.py \
  --snapshot /absolute/path/to/claude-125f1e0 \
  --manifest tools/platform-2027/claude-125f1e0-manifest.json \
  --output /external/new-relays-main
./gradlew --dependency-verification=strict --offline \
  -I tools/platform-2027/claude-probe.init.gradle \
  -I tools/platform-2027/claude-relays-overlay.init.gradle \
  -DclaudeSnapshot=/absolute/path/to/claude-125f1e0 \
  -DclaudeManifest=/absolute/path/to/Work/tools/platform-2027/claude-125f1e0-manifest.json \
  -DclaudeProbeSha=125f1e0c970a0e7105e26ba723cdece47fa11ed1 \
  -DclaudeModules=anatomy-v2,exercise-visual-2027,editorial-2027,experience-2027 \
  -DclaudeAndroidOverlay=/external/new-relays-main \
  :app-ui:testDebugUnitTest --tests '*ClaudeEditorialRelayTest' \
  --tests '*ClaudeExplorerRelayTest' --tests '*ClaudeTodayRelayTest'
./gradlew --dependency-verification=strict --offline :app-ui:testDebugUnitTest \
  --tests '*EditorialInterimMigrationTest' --tests '*AndroidSceneViewportTest' \
  --tests '*EditorialPersistenceTest' --tests '*EditorialExportRelayTest'
```

Le planner `claude_compat.py` reste le point d'entrée au prochain HEAD : lire les seuls deltas,
ne pas réappliquer un patch 125f1e0 sur un SHA nouveau sans revue. Ce profil valide la préparation,
pas l'embarquement au produit, une suite UI complète ou une mort réelle de processus.

## Host Explorer / Anatomy candidat — 9 octobre 2026

**PRÉPARATION PLATEFORME — NON NORMATIVE.** Tests verts ≠ adoption Claude. Le host, ses slots,
son repli typographique et le bridge SelectTarget restent disponibles/adaptables/rejetables.
[Contrat et graphe](../../docs/contracts/WORK-EXPLORER-HOST-CANDIDATE-2027.md),
[statuts/relais/preuves](../../docs/PLATFORM-2027-EXPLORER-HOST.md). Aucun remplacement produit.

Préparer un overlay frais avec `claude_relays_overlay.py`, puis utiliser le même profil relay
125f1e0 documenté ci-dessus (les deux init scripts, snapshot/manifeste/SHA/modules/overlay).
Tâche `:app-ui:testDebugUnitTest`, sélection strictement bornée :

```sh
--tests '*ClaudeExplorerHostTest' \
--tests '*ClaudeExplorerSaverBudgetTest' \
--tests '*ClaudeExplorerRelayTest.versionedState*' \
--tests '*ClaudeExplorerRelayTest.nativeInverse*' \
--tests '*ClaudeExplorerRelayTest.composeSavedState*'
```

Host : cinq guides × deux thèmes × trois échelles (1/1,5/2) × deux largeurs (280/600 dp),
layout de texte intégral, labels Unicode synthétiques **test-only**, actions/focus/gestes,
chargement worker/annulation et restauration/lifecycle simulés. SDK34/36 ; la mesure Saver est
SDK36 seulement. Baseline codec 57467b9 figée dans `ClaudeLegacySaverBaseline.kt` **test-only**,
jamais appelée par le host et sans impact sur le corpus.

Rapports : `app-ui/build/reports/platform-2027-host/saver-restore.json` et petites captures
Robolectric natives du host au grand texte. « Froid » = premier decode d’une fixture/codec après
préparation commune, pas JVM vide. Neuf échantillons chauds par ligne ; allocation JVM par thread
approximative ; worker round-trip séparé. Aucune extrapolation Galaxy/TalkBack/GPU/mort OS.
Le test planner Python (4 cas) et la vérification overlay complètent la preuve, sans gate.
Restaurer les outils/cache lorsque perdus avec le script épinglé, conserver vérification stricte,
verrous et checksums ; un téléchargement transitoirement refusé n’autorise aucune version alternative.
