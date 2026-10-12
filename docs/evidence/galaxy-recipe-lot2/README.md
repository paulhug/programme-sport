# Preuves du deuxième checkpoint Work — issue #2

10 octobre 2026. Base distante `cba8d416d76a58cbb2446ab1f19e1eb4963b600e`, arbre
`f7b81d5d1d2525f0860d553ee2b6be5c386476a1`. Le checkout de vérification local
`7fc47bc5c04f7ea9dbe8e14ddca474620377ff9e` est un snapshot de sources, **pas cet historique distant**.
Publication différentielle sur le vrai arbre distant, parent conservé, lease de branche et contrôle
des blobs inchangés. Aucun historique local reconstruit poussé.

## Validation obtenue

| Niveau | Résultat | Ce que cela ne démontre pas |
| --- | --- | --- |
| App, JVM/Robolectric API34 | 51 cas, 14 classes, verts | Exécution ART, GPU, localisation physique ou Gemma réel |
| Engine JVM | 11 cas, 2 classes, verts | Praticabilité ou sécurité des étapes de montagne |
| Connectors hôte | 12 cas, 2 classes, verts | Qualité des tuiles rendues/cache natif Galaxy |
| Fixtures terrain hors ligne, Python | 3 contre-tests verts, réponses et hashes rejoués depuis ZIP | Parcours privé de 81 km, raccord topologique IGN↔OSM ou évaluation terrain |
| Instrumentation Android | `compileDebugAndroidTestKotlin` réussi ; **non exécutée** | SQLCipher/Keystore/PSS natifs ; aucun appareil connecté |
| Contrôles statiques | imports Compose, claviers de saisie et `git diff --check` verts | Conformité visuelle à toutes les décisions Claude |
| Scan de confidentialité | Index du snapshot de vérification uniquement, résultat dans `index-scan.json` ; ZIP décompressé contrôlé | Arbre distant entier, nouvelle preuve full-history, ou absence absolue de toute donnée sensible |

**74 cas hôte distincts + 3 contre-tests Python**, aucun échec/skip dans les classes comptées.
`targeted-tests.json` donne chaque nom de cas, timestamp et hash du rapport JUnit. Le filtre API34
du banc exclut `LocalModelProviderTest` configuré API36 : demandé au premier passage mais absent
des exécutions, explicitement exclu des comptes. Les nouveaux tests d’identité fichier/runtime
utilisent API34 et passent. Les 149 cas du premier lot et les 2 496 du Run65 sont historiques,
non additionnés et non déclarés rejoués. Pas de gate complet, lint complet, APK ou CI déclenchés.

Commandes ciblées (wrapper local de transport, dépôts originaux et vérification stricte conservés) :

```sh
python ../run-gradle.py --dependency-verification=strict \
  :app-ui:testDebugUnitTest \
  --tests '*HealthSummaryRecipeTest' --tests '*HealthLongHistoryRecipeTest' \
  --tests '*HealthMetricAggregationJourneyTest' --tests '*HealthArchiveBrowseRegressionTest' \
  --tests '*OutdoorPositionDiagnosticTest' --tests '*OutdoorLocationUiTest' \
  --tests '*AssistantRuntimeEvidenceTest' --tests '*AssistantFileIdentityRecipeTest' \
  --tests '*InferencePreparationRaceTest' --tests '*AssistantLifecyclePlatformTest' \
  --tests '*MapLibreCacheProtocolTest' \
  --tests '*NativeMapStyleEpochTest' --tests '*MapNativeLifetimeTest' --tests '*MapLibreStyleTest' \
  :app-ui:compileDebugAndroidTestKotlin
python ../run-gradle.py --dependency-verification=strict \
  :engine-core:test --tests '*RouteMathTest' --tests '*RouteTerrainUnknownRecipeTest' \
  :connectors:testDebugUnitTest --tests '*MapResourceAuditTest' --tests '*RouteReliefDurationRecipeTest'
python -m unittest discover -s tools/galaxy-recipe -p 'test_*.py'
python tools/galaxy-recipe/terrain_bench.py
python tools/check_compose_imports.py
python tools/check_field_keyboards.py
git diff --check
python tools/check_repository.py --output docs/evidence/galaxy-recipe-lot2/index-scan.json
```

Les passages intermédiaires ont révélé des erreurs de compilation et de préparation de fixtures,
corrigées avant le dernier passage réussi. Notamment, le test d’empreinte doit forcer une lecture de
hash plutôt qu’utiliser un reçu synthétique actuel, faute de quoi il atteint le moteur natif hors
périmètre de ce test hôte. Le test final rejoue le vrai refus de hash **avant JNI**. Les modules
Engine/Connectors verts proviennent de leurs rapports ciblés conservés.

## Coût Santé hôte

`health-summary-host-costs.json` : 20 161 en-têtes sur douze années, deux familles et deux buckets
conservés ; page ≤256. Index froid + synthèse : **3 675,80 ms**, synthèse chaude : **2 814,64 ms**,
Framework SQLite Robolectric API34. Delta du heap : 59 768 816 octets ; **pas une mémoire maximale**.
Ces valeurs sont un relevé hôte sans seuil d’acceptation ni extrapolation au téléphone.

Le test natif ajouté utilise un UID debug jetable marqué explicitement ; il refuse une archive
existante avant insertion. Nettoyage limité à ses données synthétiques après ce garde. Il est compilé,
pas exécuté. Coût SQLCipher/Keystore/PSS réel toujours à mesurer.

## Frontière physique et produit

- GPS : diagnostic éphémère volontaire implémenté ; aucun écart Galaxy mesuré. Projection numérique
  et GeoJSON transmis ne prouvent pas l’alignement des tuiles ou le symbole GPU.
- Terrain : [preuves publiques et attribution](public-terrain/README.md). Les versions serveur varient,
  les tags OSM ne sont pas rapprochés aux itinéraires IGN. Adaptation/sécurité toujours **NON ÉVALUÉES**.
- Gemma : test de fichier/race avec **12 octets synthétiques** et vérification d’empreinte avant JNI.
  Aucun modèle de 2,41 Go chargé, aucune conversation générée par Gemma réel.
- Santé : synthèse typed pluriannuelle = préparation plateforme pour adoption Claude. Elle ne remplace
  pas un total d’activité vérifié ni l’accueil/les vues familiales encore bornées.
- Experience : [matrice conservée](../../GALAXY-0460-PRODUCT-FIDELITY.md), aucune fidélité physique
  nouvellement déclarée. Branche Claude, Editorial, Preview, version et politiques durables inchangés.

Les artefacts ne contiennent que lieux publics et jeux synthétiques. Le diagnostic de position ne
persiste rien. `source-manifest.json` décrit la différence de sources et leurs hashes pour ce lot.
