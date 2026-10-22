# Cartes régionales — raccord Android

Branche : `grok/regional-map-android-20261023`, fille de `grok/offline-regional-maps-20261023` @ `64e7ec3c`.
Référence Codex observée avant le commit de ce lot : `codex/studio-coach-20261020` @ `19ee501a58dac34a013a080c3c84175d33585152`.
Depuis `ab48cf4c`, aucun commit de cette branche ne touche `MapLibreRouteRenderer.kt` ni `NativeMap.kt`. Le dernier commit Codex, `19ee501a`, ne modifie que `NativeFunctionalConvergenceTest.kt`.
Ce fichier de rendu est modifié ici, de façon ciblée. Les branches Codex, Claude, Samsung et `main` ne sont pas modifiées. Les plafonds `.omap` non plus.

Le lot JVM précédent n'est pas recommencé. Il est relu par le moteur déjà dans l'application.

## Ce qui est branché

`NativeRouteMap` propose « Région hors ligne » et « Importer une archive régionale ».
L'import lit un document choisi par l'utilisateur, refuse un fichier au-dessus du budget proposé, et prend le slug dans les métadonnées PMTiles, pas dans le nom de fichier.
Le dossier est `filesDir/regional-maps`, distinct des `.omap`.

Quand la puce est active et qu'une archive prête couvre le centre :

- `routeMapStyle` n'émet plus de tuile raster ;
- la source `regional` est `pmtiles://file://` plus le chemin absolu ;
- les couches `water`, `roads`, `paths`, `places` passent avant le parcours ;
- le parcours, la trace mesurée, les marqueurs et la position restent des GeoJSON séparés ;
- un segment de taille inférieure à 2 n'est pas dessiné, comme avant.

Quand la puce est active et qu'aucune archive ne couvre le point, le style n'a ni raster ni PMTiles. Le texte affiché est : « Région non téléchargée. Aucune route n'est inventée. »

`GuardedMapResources.setOnline` reste faux dans ce mode. `nativeTileRequestAllowed` refuse `pmtiles://` et `file://`. Le protocole fichier de MapLibre 13.6.1 ne passe pas par ce transport : la documentation et maplibre-native#4360 décrivent `LocalFileSource` en C++, avec `seek`, pour `pmtiles://file://`. `asset://` reste interdit. Le test instrumenté compte les requêtes HTTP et échoue si l'une part. Il n'a pas encore été exécuté ici.

## Noms

Pas de glyphes distants, pas de police empaquetée. Les noms utiles (au plus 24) sont lus dans les tuiles puis dessinés avec la police du téléphone, comme les étiquettes IGN déjà locales. Un nom de chemin est un point, pas une étiquette le long du trait. Ce n'est pas toute la toponymie.

## Stockage

`presence` ne charge plus le fichier d'un bloc. Le SHA-256 est calculé par tampons de 1 Mio et mis en cache sur taille et date. Un fichier de 16 Mio a été hashé en 64 ms sur cette JVM (`2026-10-22T23:18:05Z`). Ce n'est pas une mesure téléphone. Un hash de 128 Mio resterait un coût d'ouverture, hors du fil UI : l'écran le lance sur `Dispatchers.IO`.

La reprise après mort du processus est testée par un second JVM arrêté avec `Runtime.halt` entre les renommages. Le processus suivant publie la dernière paire fichier/manifeste dont le hash avait été vérifié. Un lien symbolique n'est pas suivi. Un slug `../` est refusé. Une décompression au-delà de la limite est refusée.

Les plafonds 128 Mio / 512 Mio restent une proposition. Les ajouter aux 256 Mio IGN ferait jusqu'à 768 Mio si Codex ne décide pas d'un budget unique. `OfflineMapLimits` n'est pas modifié.

## Sources

Le pipeline Geofabrik est décrit dans `tools/regional-map/from_geofabrik.sh`. `osmium` n'est pas installé ici : aucun PBF de 400–600 Mio n'a été téléchargé. Les deux archives exécutées restent les extraits API du lot précédent, ODbL, © contributeurs OpenStreetMap. Pas de serveur de tuiles public.

## Preuves

Exécuté sur cette machine :

- `:engine-core:test --tests com.programmesport.regional.RegionalMapTest` : 7 tests, 0 échec, `2026-10-22T23:18:05Z`. Inclut la mort de processus (`halt` 77) pour deux points de coupure, le hash 16 Mio, le lien symbolique et l'import.
- `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.MapLibreStyleTest` : vert, y compris le style PMTiles sans URL http. Robolectric, pas un GPU.
- `:app-ui:assembleDebug` et `:app-ui:assembleDebugAndroidTest -PregionalNativeTest=true` : `BUILD SUCCESSFUL` en 2 min 42 s. APK debug de test seulement. Rien n'est publié.

Tentative d'émulateur, non concluante :

- KVM est utilisable par root (`emulator -accel-check` : KVM version 12). Émulateur 37.2.12.0. Image `system-images;android-34;google_apis;x86_64`.
- `avdmanager` 12.0 répond `Error: AVD not created. null` (avertissement SDK XML version 4). Un `config.ini` écrit à la main a bien lancé l'émulateur.
- L'émulateur a relevé la RAM invitée à 2560 Mio malgré `-memory 2048`. L'hôte a 4024496 kio et aucun swap. `MemAvailable` est tombé à 0 et le processus est mort avant `sys.boot_completed`. Aucun APK installé, aucun `queryRenderedFeatures`, aucune capture.
- Donc : pas de pixel MapLibre, pas de mode avion, fonctionnalité non terminée.

Non exécuté :

- Le test `RegionalMapNativeTest` est compilé dans l'APK de test seulement si `-PregionalNativeTest=true`. Le banc Codex ne l'embarque pas par défaut.
- Le workflow `.github/workflows/grok-regional-map-native.yml` ne part que sur cette branche, sur un runner qui a assez de RAM (le script refuse de lancer l'émulateur si `MemAvailable` est inférieur à la RAM invitée plus 1400 Mio). Il doit produire deux PNG et `build/reports/regional-map/native.json` avec `complete: true`. Tant que ce fichier ne le dit pas, la fonctionnalité n'est pas terminée.

## Pour Codex

Fichiers à relire : `MapLibreRouteRenderer.kt`, `NativeMap.kt`, `app-ui/build.gradle.kts`, le paquet `com.programmesport.regional`, le test instrumenté, le workflow.

Ne pas fusionner comme carte mondiale ni comme navigation hors ligne. Une carte affichée n'est pas un itinéraire. Le zoom 14 ne suffit pas pour un trek détaillé.
