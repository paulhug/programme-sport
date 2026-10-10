# Preuves exécutées — lot 3 Work

Base distante `165d1bdca6e4dbf9c04417c009723305bf9dbed4`, arbre `efc04f34a9e48317f0366cf20860737155da8102`.
Snapshot local de vérification `5bc95a04194bbdf5f0ad6357e4743004fa0d0497`, propre à la reprise,
**pas l’historique distant**. Claude lu/revérifié `bf21d4a4af682295f9757fc7c4ed0f898c8110db`.
Publication différentielle avec parent réel et lease ; aucune mutation de sa branche.

## Niveaux de preuve

`targeted-tests.json` est l’inventaire dédupliqué par classe/nom de cas réellement présents dans
les rapports JUnit sélectionnés. Les suites portent timestamp et source de preuve (résumé JUnit conservé + extrait de démarrage
Gradle, ou XML final et hash disponible) ; les suites historiques
non demandées à ce lot sont exclues, même si leurs XML subsistent dans `build/`.
**64 cas hôte distincts**, 18 classes, verts ; **5 contre-tests Python**. Aucun cumul des passages,
74/149 cas anciens ou 2 496 tests de Run65.

- JVM/Robolectric **API34**, Framework SQLite avec moteur natif pour `HealthReadCacheTest`,
  Compose/Skia et callbacks Android simulés. Propriétaire natif : latch/exécuteur contrôlé,
  **ni JNI LiteRT-LM ni poids Gemma**. OSM : réponses publiques exactes, fixture préexistante.
- `compileDebugAndroidTestKotlin` compile l’instrumentation Samsung/Health/SQLCipher/Keystore
  existante ; **aucun test instrumenté exécuté**, aucun appareil adb connecté.
- Cinq nouveaux contre-tests Python de topologie/accès/couverture/exactitude des réponses,
  exécutés hors ligne. Les trois tests du lot 2 ne sont pas ajoutés comme nouvelles preuves.
- `check_destinations`, `check_compose_imports`, `check_field_keyboards`, `git diff --check`.
- Scan confidentialité : index du checkout de vérification et archives récursives ; **pas l’arbre
  distant complet ni le full-history Run65**. Résultat dans `index-scan.json`.

Les sélections intermédiaires `targeted-first-pass.json`, `targeted-second-pass.json` et
`targeted-third-suites.json` conservent les résultats de leurs suites. Le troisième passage comportait
un échec du nouveau banc Finder : tap sur une tuile hors viewport du dialogue ; le banc final fait
un scroll explicite avant le tap. Les premiers essais ont aussi corrigé des fixtures : one-shot
Robolectric représenté par un listener supplémentaire, getter de DataStore créant un nouvel owner,
point de poids absent du modèle d’épisode. Aucun échec intermédiaire présenté comme passage vert.

## Reproduction ciblée

Wrapper local de transport des dépendances vers leurs dépôts originaux ; vérification stricte et
verrous conservés, SDK37, Java21 compilation/Java17 tests, SDK Samsung officiel 1.1 épinglé.
Le filtre d’environnement n’exécute qu’API34 : API28/29/36 et GPU/ART réels non prouvés.

```sh
python ../run-gradle.py --dependency-verification=strict \
  :connectors:testDebugUnitTest --tests '*OsmTopologyEvidenceTest*' \
  :app-ui:testDebugUnitTest \
  --tests '*OutdoorLocationControllerTest*' --tests '*OutdoorMapLocationTest*' \
  --tests '*OutdoorCameraTargetTest*' --tests '*NativeMapGestureHostTest*' \
  --tests '*MapLibreStyleTest*' --tests '*MapNativeLifetimeTest*' --tests '*VisibleTileLoaderTest*' \
  --tests '*NativeTaskWorkerTest*' --tests '*RemoteInferenceBindingTest*' \
  --tests '*InferencePreparationRaceTest*' --tests '*AssistantRuntimeEvidenceTest*' \
  --tests '*AssistantFileIdentityRecipeTest*' --tests '*AssistantLifecyclePlatformTest*' \
  --tests '*HealthReadCacheTest*' --tests '*HealthSummaryRecipeTest*' \
  --tests '*FeatureFinderRecipeTest*' --tests '*ExerciseSearchRecipeTest*' \
  :app-ui:compileDebugAndroidTestKotlin
python tools/galaxy-recipe/terrain_evidence.py
python -m unittest discover -s tools/galaxy-recipe -p test_terrain_evidence.py -v
python tools/check_destinations.py
python tools/check_compose_imports.py
python tools/check_field_keyboards.py
git diff --check
python tools/check_repository.py --output docs/evidence/galaxy-recipe-lot3/index-scan.json
```

Cette commande regroupe les sélections réellement faites en plusieurs passages, sans exiger une
nouvelle exécution de toutes les classes pour un changement documentaire. `validation-runs.json`
consigne les commandes/retours effectifs. Pas de gate complet, APK, CI ou Release déclenchés.

## Mesure Santé comparable

Même archive synthétique de **20 161 en-têtes**, 2014–2026, deux familles/source/unité et deux
buckets annuels. Index froid + synthèse : **4 052,25 ms**. Nouvelle instance de lecteur sur le
**même index chaud**, sans cache d’owner : **2 981,82 ms**. Lecture suivante, résultat réutilisé
avec les deux reçus : **159,21 ms**. Égalité complète et référence de résultat identique testées.
`health-summary-costs.json` porte les valeurs exactes et le delta de heap **non maximal**.

Relevé ordonné unique hôte, sans seuil d’acceptation, statistique ou extrapolation à Galaxy.
La lecture cache vérifie encore les têtes/corrections ; elle ne signifie pas zéro SQL. Aucun
changement du budget de pagination ≤256, de source ou de total physiologique. Grandes archives
privées et coût SQLCipher/Keystore/PSS restent ouverts.

## Terrain et preuves physiques

`terrain-evidence.json` rejoue le ZIP public du lot 2, hashes vérifiés. Témoin topologique OSM
71375870 → 208740922 inversée, même nœud/coordonnées ; deux voies, aucune recommandation.
220 relations, **16 incomplètes dans l’emprise téléchargée**. Aucun tag manquant comblé,
aucun transfert IGN/OSM ni nearest-neighbour. Une géométrie identique future ne suffirait pas
à certifier identité, accès actuel, pont/tunnel ou sécurité.

Le contrôleur et la projection/GeoJSON de diagnostic sont des preuves distinctes du GPU/repère
physique. Aucun écart Galaxy mesuré, aucune vraie conversation Gemma, aucun poids réel ni
émulateur/system-image/KVM disponible dans cet environnement. Compilations/tests internes
n’ont pas modifié l’APK installée. Today, 201 exercices/5 guides et borne Editorial préservés.
