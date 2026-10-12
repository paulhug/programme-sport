# Preuves du lot 4 — Android réel sur émulateur, sans Galaxy

Base Work `09d61e21aa406d5b81183e6d76492eb633111435`, arbre
`2c2000f75cca5b755054447b72f975c53f537e5d`. Claude lu/revérifié
`bf21d4a4af682295f9757fc7c4ed0f898c8110db`, aucune adoption nouvelle.
Le snapshot local `39e532f50aadf184df3093b2b81d82f2532204e3` n'est pas l'historique distant.
[Rapport](../../GALAXY-0460-LOT4.md), [reproduction du banc](../../../tools/native-durability/README.md).

## Nature des preuves

- `targeted-tests.json` : classes/nom des cas réellement présents dans les XML sélectionnés,
  durées et empreintes des rapports. Pas de cumul de passages ni de vieux XML de `build/`.
  Hôte JVM/Robolectric **API34** ; autres APIs non exécutées dans ce filtre.
- `binding-before.json` : contre-test de requête en file rouge avec l'ancien client.
- `native-ipc-before.json` / `native-ipc-after.json` : vrais résultats du listener Android,
  JNI LiteRT-LM et service `:inference` dans un PID distinct. Le premier essai de reprise
  échouait ; le final vérifie le nouveau PID et la raison exacte d'absence de poids.
- `native-health-interrupted-fixture.json` : échec réellement conservé sur base synthétique
  zéro octet après crash, avant remise à zéro de cette fixture seule. Pas de récupération produit.
- `native-map-cadence-before.json` / `native-map-after.json` : premier fix rendu puis rafale
  trop rapprochée pour la cadence Android ; campagne finale complète, avec source du banc
  corrigée, caméra/marqueur/projection, arrêt/reprise et image native de libellé.
- `native-timeout-control.json` : expiration volontaire à cinq secondes, `complete=false`,
  arrêt de la fixture et absence du PID UI vérifiée. Aucun cas fonctionnel compté comme vert.
- `native-environment.json` : API/ABI/modèle, animation et Bluetooth de l'installation.
  **Émulateur API34 x86_64, SwiftShader/TCG sans KVM** ; Keystore émulé, pas certification TEE.
- `validation-runs.json`, `native-attempts.json`, `source-manifest.json` : provenance et
  résultats finalisés avant publication. Aucun poids, APK, archive personnelle ou log brut publié.
- `index-scan.json` : index du checkout de vérification, pas full-history ni tous les blobs distants.

**15 cas hôte et 11 gardes Python verts ; quatre cas natifs distincts réussis** dans les deux
campagnes finales complètes IPC et carte. **Archive dense non qualifiée à 600 s**, pas de mesure
SQLCipher/cache/PSS récupérée. Le classificateur et la correspondance des sélections ont également
été rejoués sur les deux exports natifs positifs ; aucun cumul de campagnes anciennes ou échouées.

Un résultat natif absent/incomplet/échoué n'est jamais promu vert. Les refus de marqueur avant
lancement n'ajoutent aucun cas. Chaque APK interne installé a été comparé par SHA-256 ; les versions
de source des campagnes qualifiées sont conservées même lorsque le banc a ensuite été corrigé.
L'échec IPC initial porte ses propres empreintes d'APK et précède la variante finale qualifiée.

## Reproduction ciblée

Transport local vers les dépôts de dépendances originaux, vérification stricte et verrous inchangés.
JDK21 compilation, JDK17 tests, SDK37 et AAR Samsung 1.1 officiel épinglé. Les assemblages internes
ne sont ni des candidates Preview ni des artefacts à remettre au propriétaire.

```sh
python ../run-gradle.py --dependency-verification=strict \
  :app-ui:testDebugUnitTest --tests '*MapLabelImagesTest' \
  --tests '*MapLibreStyleTest' --tests '*MapNativeLifetimeTest' \
  --tests '*RemoteInferenceBindingTest' \
  :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
python -m unittest discover -s tools/native-durability -p 'test_*.py'
python tools/check_compose_imports.py
python tools/check_destinations.py
python tools/check_field_keyboards.py
git diff --check
```

La commande regroupe les sélections réellement faites en plusieurs passages. Le contrôle complet
de livraison et l'historique distant intégral restent distincts, aucun Actions déclenché.

Sur l'émulateur jetable choisi, chaque campagne utilise le wrapper existant ; sélectionner les
méthodes du [rapport de résultats](native-attempts.json), budgets d'instrumentation 360/480/600 s
(cinq secondes seulement pour le contrôle volontaire de timeout) :

```sh
python tools/native-durability/platform.py --serial emulator-5556 \
  --adb /chemin/vers/android-sdk/platform-tools/adb --disposable-install \
  --classes com.programmesport.adaptive.NativePlatformDurabilityTest#isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath,com.programmesport.adaptive.NativePlatformDurabilityTest#embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim \
  --timeout 360 --output /chemin/hors-depot/native-ipc
```

Le chemin d'output reste hors Git ; publier uniquement les métadonnées synthétiques relues.
Pour la position injectée, attendre les frames natives avant les requêtes de rendu ; exporter les
résultats puis révoquer les permissions de la fixture debug. Aucune permission Santé ni poids téléchargés.

## Limites

Le GPS du banc est injecté : il exerce Android → contrôleur → caméra/GeoJSON et rendu, pas une
localisation satellite ni un rayon d'erreur réel. Une réponse PNG synthétique n'atteste pas le réseau
IGN/cache/rate-limit physique. Animations réduites et rendu logiciel ne valent pas preuve de fluidité
Galaxy, pinch, rotation/boussole par geste ou relief. Un JNI callable et une bonne reprise IPC ne
valident ni chargement des poids ni inférence Gemma, mémoire du modèle ou longues conversations.

Les dates synthétiques 2014/2026 sont deux îlots de données, pas douze années de couverture continue.
Les coûts éventuels du banc Santé sont un relevé ordonné unique TCG ; PSS final n'est pas un pic et
aucun rapport de performance hôte/émulateur/Galaxy n'est calculé. Pas de suppression de limites
de lecture, faux zéro, consentement implicite, règle de terrain sûr ou intégration Experience nouvelle.
