# Kit Outdoor Work — non normatif

Régénérer les faits depuis les sources présentes, sans Gradle, réseau, stockage privé ou
modification produit :

```sh
python tools/outdoor/build_outdoor_inventory.py
python -m unittest discover -s tools/outdoor -p 'test_*.py'
```

Sorties : `docs/generated/outdoor-2027/inventory.json`, `capabilities.csv`, `SUMMARY.md`,
`source-manifest.json`. JSON contient sources/classes/API, extraits et lignes, contrats,
tests exécutés ou seulement repérés, maturité de revue, limites, couche de preuve,
intégrations Android candidates, déclarations SavedState et URLs littérales. Le CSV est
une projection générée, jamais une deuxième vérité maintenue à la main.

Requêtes :

```sh
python tools/outdoor/build_outdoor_inventory.py --query --galaxy
python tools/outdoor/build_outdoor_inventory.py --query --maturity 'SIMULÉ / ROBOLECTRIC UNIQUEMENT'
python tools/outdoor/build_outdoor_inventory.py --query --topic gestures
python tools/outdoor/build_outdoor_inventory.py --query --topic gps
python tools/outdoor/build_outdoor_inventory.py --query --topic offline
python tools/outdoor/build_outdoor_inventory.py --query --topic sources
python tools/outdoor/build_outdoor_inventory.py --query --topic savedstate
python tools/outdoor/build_outdoor_inventory.py --query --topic recreation
python tools/outdoor/build_outdoor_inventory.py --query --topic navigation
python tools/outdoor/build_outdoor_inventory.py --query --topic obsolete
python tools/outdoor/build_outdoor_inventory.py --query --local-proof --layer 'logique pure'
```

Les chemins/classes/constantes sont issus du dépôt. `capabilities.py` est un **index de revue
humaine**, lié à des ancres réelles et à l'empreinte du périmètre audité : il ne peut pas
certifier une nouvelle implémentation par simple régénération. Source manquante ou référence
inconnue : erreur explicite. Changement de source ou raccord Android : revue signalée
périmée, maturité déqualifiée, dernière preuve locale courante retirée. La conclusion précédente
reste visible comme historique à réexaminer. Une suite JVM verte ne crée jamais de preuve
JNI/GPU/Galaxy ni de qualification production globale.

`lexical_facts.savedstate_declarations` distingue `rememberSaveable` et `remember`, mais
**n'est pas un AST ni une preuve de mortalité du processus**. Les URLs sont des littéraux de
code, pas une capture réseau. `offline_private_zones: null` signifie que le stockage d'un
appareil n'a pas été observé ; aucune route utilisateur offline n'est inventée.

## Rejouer seulement les contrôles concernés

Avec le toolchain Android du dépôt, utiliser `./gradlew` ; dans le banc Work utilisé ici,
remplacer ce préfixe par `python /tmp/sport-toolchain/run-gradle.py -I
/tmp/sport-toolchain/transport.init.gradle` (JDK/SDK/AAR officiels, hors dépôt).

```sh
./gradlew :data-local:testDebugUnitTest --tests com.programmesport.OfflineMapStoreTest
./gradlew :engine-core:test --tests com.programmesport.OutdoorCapacityBoundaryTest --tests com.programmesport.OutdoorProgressTest --tests com.programmesport.RouteTerrainTest --tests com.programmesport.RouteWaypointEditsTest
./gradlew :connectors:testDebugUnitTest --tests com.programmesport.OfflineMapServiceTest --tests com.programmesport.RouteControllerTest.aLateCancelledResponseCannotReplaceASavedRoute
./gradlew :map-v2:test :navigation-v2:test :route-safety-v2:test :route-export-v2:test
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.OutdoorPlatformBoundaryTest --tests com.programmesport.adaptive.NativeMapGestureHostTest --tests com.programmesport.adaptive.RouteWaypointsDragTest --tests com.programmesport.adaptive.OutdoorLocationControllerTest --tests com.programmesport.adaptive.OutdoorLocationUiTest --tests com.programmesport.adaptive.OutdoorMapLocationTest --tests com.programmesport.adaptive.RouteItineraryJourneyTest --tests com.programmesport.adaptive.RouteProfileInspectionTest --tests com.programmesport.adaptive.MapLibreStyleTest --tests com.programmesport.adaptive.MapLibreTransportTest --tests com.programmesport.adaptive.MapNativeLifetimeTest
```

Ce sont les sélections du lot, pas une obligation de les relancer à chaque modification
Claude. Ne relancer que les contrats touchés. Aucun assemble/package APK, gate ou CI complète.

## Actualiser une preuve / la revue

Après des exécutions nouvelles, `record_local_proof.py --started-at <UTC-avant-exécution>
--xml <rapport-exact.xml> [--xml ...]` refuse XML vieux, vides, skipped, en échec ou incomplets.
Il enregistre méthodes/temps et empreintes courantes. Sauver les XML avant qu'une autre
sélection Gradle ne remplace son répertoire de rapports. Le snapshot du lot est conservé
dans `docs/evidence/outdoor-2027-work-preparation/local-tests.json`.

`--seal-reviewed-source` doit être demandé explicitement **après une vraie relecture du code**
et des conclusions de `capabilities.py`. La régénération ordinaire ne scelle rien. Cela marque
une revue technique datée, sans adoption Claude et sans certification physique.

Les contrôles Python protègent unicité/présence, références/ancres, contrats, sélection de
tests, déterminisme JSON/CSV/Markdown, requêtes, vieillissement de preuve et absence d'une
fausse intégration Android ou de routes privées inventées. Ils n'imposent ni prose, ni forme UI.
