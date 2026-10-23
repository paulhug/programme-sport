# Cartes régionales — raccord Android

Branche : `grok/regional-map-android-20261023`, fille de `grok/offline-regional-maps-20261023` @ `64e7ec3c`.
Référence Codex observée au moment de ce journal : `codex/studio-coach-20261020` @ `4697263a19f889ffb74abab09100bae93d856d8e`. Non fusionnée, non rebasée. Le moteur régional n'a pas été recopié depuis cette branche.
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

`GuardedMapResources.setOnline` reste faux dans ce mode. `nativeTileRequestAllowed` refuse `pmtiles://` et `file://`. Le protocole fichier de MapLibre 13.6.1 ne passe pas par ce transport : `LocalFileSource` en C++ fait les lectures par plage. Le compteur HTTP est branché dans `GuardedTileRequest.executeRequest`, le transport installé avant `MapLibre.getInstance`. Le remplacer après l'initialisation ne compte pas : ce n'est plus le chemin utilisé. Le test instrumenté prouve d'abord que ce transport incrémente le compteur, le remet à zéro, puis échoue si le rendu en ajoute un. Aucune URL n'est journalisée.

## Noms

Pas de glyphes distants, pas de police empaquetée. Les noms utiles (au plus 24) sont lus dans les tuiles puis dessinés avec la police du téléphone, comme les étiquettes IGN déjà locales. Un nom de chemin est un point, pas une étiquette le long du trait. Ce n'est pas toute la toponymie.

## Stockage

`presence` ne charge plus le fichier d'un bloc. Le SHA-256 reste en flux. Le cache ne s'appuie plus sur le couple taille + `lastModified()` : un fichier réécrit à longueur égale, puis redatté, change `unix:ctime` et doit être relu. Sans cet attribut, le hash n'est pas mis en cache. Ce n'est pas une mesure téléphone.

La reprise après mort du processus est testée par un second JVM arrêté avec `Runtime.halt` entre les renommages. Le processus suivant publie la dernière paire fichier/manifeste dont le hash avait été vérifié. Un lien symbolique n'est pas suivi. Un slug `../` est refusé. Une décompression au-delà de la limite est refusée.

Les plafonds 128 Mio / 512 Mio restent une proposition. Les ajouter aux 256 Mio IGN ferait jusqu'à 768 Mio si Codex ne décide pas d'un budget unique. `OfflineMapLimits` n'est pas modifié.

## Sources

Le pipeline Geofabrik est décrit dans `tools/regional-map/from_geofabrik.sh`. `osmium` n'est pas installé ici : aucun PBF de 400–600 Mio n'a été téléchargé. Les deux archives exécutées restent les extraits API du lot précédent, ODbL, © contributeurs OpenStreetMap. Pas de serveur de tuiles public.

## Preuves

Exécuté sur cette machine :

- `:engine-core:test --tests com.programmesport.regional.RegionalMapTest` : 8 tests, 0 échec, `2026-10-23T01:14:37Z`. Le huitième refuse un fichier réécrit puis redatté. Les `halt` 77 précédents restent verts.
- `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.MapLibreStyleTest` : vert, y compris le style PMTiles sans URL http. Robolectric, pas un GPU.
- `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.MapLibreTransportTest` : 3 tests, 0 échec, `2026-10-23T01:17:18Z`. Le transport installé compte une tentative avant le consentement, sans conserver l'URL.
- `:app-ui:assembleDebug` et `:app-ui:assembleDebugAndroidTest -PregionalNativeTest=true` : `BUILD SUCCESSFUL` en 2 min 42 s. APK debug de test seulement. Rien n'est publié.

Cause vérifiée du run [39873094616](https://github.com/paulhug/programme-sport/actions/runs/39873094616), job `native`, SHA `ad6621a3` :

- `compile` et les assemblages Gradle sont verts. Aucune assertion de `RegionalMapNativeTest`. Aucun pixel.
- `native.json` : `hostAvailableMb` 6960. Ce n'est pas un manque de RAM.
- Arrêt avant le boot : `Not enough space to create userdata partition. Available: 6010.96 MB, need 7372.80 MB.`
- `avdmanager` a été refusé parce que `ANDROID_SDK_HOME` pointait vers le dossier temporaire, contrairement à `accelerated.py`. Le `config.ini` de repli écrivait `disk.dataPartition.size=2048M`. Cette forme a été ignorée. L'émulateur a demandé la taille par défaut de l'image, environ 7,2 Gio.
- Run [39883196287](https://github.com/paulhug/programme-sport/actions/runs/39883196287) : assemblage des APK terminé, puis Gradle s'arrête en créant `build/reports/problems`. `--no-problems-report` évite cet arrêt. `prepare_disk.py` retire les intermédiaires avant le boot.
- Run [39885743637](https://github.com/paulhug/programme-sport/actions/runs/39885743637) : `prepare_runner_space.py` sous `sudo` a créé `build/reports/regional-map` en root. L'écriture suivante a répondu `Permission denied`. Le dossier est maintenant créé avant `sudo`, comme le fait la campagne Codex.
- Run [39887587354](https://github.com/paulhug/programme-sport/actions/runs/39887587354), SHA `baddb374`, artefact `12474451006`. Le boot n'est plus en cause. `native.json` : `avd` = `avdmanager`, userdata configurée `2147483648` octets (la valeur précédente lue était `838860800`), `freeBytes` `14270730240`, `hostAvailableMb` `6993`, `instrumentExit` `0`, `instrumentOk` faux, `screenshots` vide. `instrumentation.txt` nomme `RegionalMapNativeTest` puis `shortMsg=Process crashed.` Le journal d'émulateur (7 299 octets, non tronqué) dit `Boot completed in 55904 ms`, puis une création et une destruction de `VkInstance` pour `maplibre-native`. Le stdout de `native_render.py` est vide dans le journal du job : `SystemExit(1)` sans message. Aucun logcat n'était archivé. La pile n'est donc pas encore connue. Ce n'est pas un nouveau programme AVD.
- La tentative locale précédente (émulateur tué à 2560 Mio sur un hôte de 4 Gio) reste vraie et ne qualifie rien.
- Tant que le nouveau `native.json` ne contient pas `complete: true`, la campagne CI n'est pas close. Pas de mode avion. Le commit `9868fc62` archive `logcat.txt` (URLs retirées) et des étapes `REGIONAL_MAP` sans coordonnées. Il n'a pas pu s'exécuter : le run [39918230538](https://github.com/paulhug/programme-sport/actions/runs/39918230538) échoue en deux secondes, `runner_id` 0, annotation exacte « The job was not started because recent account payments have failed or your spending limit needs to be increased. » Le même refus frappe au même moment les workflows Codex (`39917446781`, `39917446742`). Ce n'est pas un nouveau plantage de carte ni un problème d'AVD. Relancer le workflow avant régularisation de la facturation ne produit aucune pile.
- Pile locale du même `Process crashed`, émulateur API 34, `2026-10-23T07:57:00Z`, pid `com.programmesport.adaptive.debug`, signal 11, adresse 0. `#00 mln::android::MapRenderer::actor() const`, `#01 AndroidRendererFrontend::queryRenderedFeatures`, `#23 RegionalMapNativeTest.render$lambda$7`. Le test appelait `queryRenderedFeatures` dès `style.isFullyLoaded`, avant toute frame, et rappelait `getMapAsync` toutes les 150 ms. Ce n'est pas un abort gzip PMTiles. Le correctif attend une frame complète sur la MapView courante, puis interroge la boîte réelle de la vue. Les assertions de noms, de zoom, de pixels, de compteur HTTP et d'archive corrompue restent.
- Rejeu local `2026-10-23T08:19:08Z`–`08:22:50Z`, mêmes APK reconstruits, `INSTRUMENTATION_STATUS_CODE` 0, `OK (1 test)`, `INSTRUMENTATION_CODE` -1 (`RESULT_OK`). Courmayeur : 84 noms dont Strada della Val Ferret et Sentiero per Rifugio Boccalatte-Piolti, zoom déplacé, PNG 244006 octets, 984 pixels hors fond. Aoraki : 29 noms dont Hooker Valley Track et Red Tarns Track, PNG 227500 octets, 863 pixels. Le seul `unexpected-http` est la sonde avant remise à zéro. L'archive retournée octet du milieu n'est pas prête : le test entier est vert, donc `CORRUPT` et `open` nul aussi. Ce n'est pas le mode avion du système, pas un Galaxy, pas le GPU logiciel du workflow CI. L'image `google_apis` a refusé `-gpu guest` et est tombée sur lavapipe. L'hôte a 4 Gio ; le plancher RAM de l'émulateur a été abaissé localement dans le binaire, non versionné. Les zooms 12–14 de ces deux fixtures montrent le village, pas le détail d'un trek. Les archives plus larges sont décrites dans `REGIONAL-MAP-PRODUCTION-20261023.md`.

## Pour Codex

Fichiers à relire : `MapLibreRouteRenderer.kt`, `NativeMap.kt`, `app-ui/build.gradle.kts`, le paquet `com.programmesport.regional`, le test instrumenté, le workflow.

Ne pas fusionner comme carte mondiale ni comme navigation hors ligne. Une carte affichée n'est pas un itinéraire. Le détail ajouté ensuite est dans `REGIONAL-MAP-PRODUCTION-20261023.md` : trois archives zoom 12–17, sous les 64 Mio, index racine seul.
