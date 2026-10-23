# Cartes régionales hors ligne — PMTiles, hors France

Branche : `grok/offline-regional-maps-20261023`.
Base vérifiée : `codex/studio-coach-20261020` @ `ab48cf4c083193466b75ccb57a2724f32827a1d8`.
Le 2026-10-23 cette branche de référence a avancé de deux commits, jusqu'à `cd028c2775fc94646f50057a6d465c98708699bc` (coupures GPS et réceptions Experience). Ils ne touchent aucun fichier de carte. Cette livraison reste parentée sur le SHA vérifié ; la fusion vise la pointe de `codex/studio-coach-20261020`.
Les branches Codex, Claude, GrokBot, Samsung et `main` ne sont pas modifiées.
N5, N6 et N9 ne sont pas recommencés. Le plafond IGN n'est pas modifié : 64 Mio par paquet `.omap`, 256 Mio, 20 dossiers (`OfflineMapLimits`).

## Décision

MapLibre Android `org.maplibre.gl:android-sdk:13.6.1` lit déjà une archive PMTiles locale. Le protocole existe depuis 11.7.0. La dépendance n'est pas montée.

URL à donner au style : `pmtiles://file://` plus un chemin absolu dans le dossier privé de l'application (`filesDir`). Trois barres : `pmtiles://file:///data/.../published.pmtiles`.

Ne pas utiliser `pmtiles://asset://`. Sur cette ligne de versions, les lectures par plages échouent dans les assets (maplibre-native#4360) et le processus peut tomber.

MapLibre ne télécharge pas le pack. Le téléchargement, l'import, le hash et la publication sont à l'application. Aucune tuile n'est prise sur `tile.openstreetmap.org` ni `vector.openstreetmap.org`.

## Deux familles

| | Paquet IGN existant | Archive régionale |
|---|---|---|
| Fichier | `.omap` chiffré AES-GCM | `published.pmtiles` + `published.json` |
| Dossier | celui de `OfflineMapStore` | `regional-maps/<slug>/` |
| Contenu | extrait lié à un parcours | fond vectoriel public d'une région |
| Prêt | `verify` relit chaque page | hash SHA-256 du fichier entier et en-tête PMTiles v3 |

Un PMTiles n'est jamais présenté comme un `.omap`.

## Lecture native et clair

L'archive est de la donnée géographique publique (ODbL), pas une trace, une note ou une position de la personne. MapLibre lit le fichier par plages. Le chiffrer imposerait une copie claire de toute l'archive pour la même lecture. Cette copie n'est pas faite.

Le fichier ne contient pas la trace de la personne. Le style superpose le parcours déjà en mémoire comme source GeoJSON `route`, au-dessus des chemins, sans joindre un trou. Le nom de fichier est le slug de région (`it-courmayeur`, `nz-aoraki`), jamais une coordonnée, un identifiant de sortie ou une note.

## Publication

`RegionalMapStore.publish` écrit `incoming`, fsync, relit le hash, puis seulement après renomme vers `published`. Un fichier `incoming` ou `*.partial` n'est pas prêt. Un hash faux ou un en-tête illisible est `CORRUPT`, et `open` rend null. Si le renommage casse après que l'archive valide a été mise de côté, elle est remise en place et reste `READY` : `previous` ne devient pas la seule copie. Un remplacement rejeté avant cela laisse aussi le `published` précédent. `delete` retire le dossier. Le budget proposé, séparé, est 128 Mio par archive et 512 Mio au total. Codex décide s'il partage le budget téléphone avec les 256 Mio IGN. Ce code ne change pas `OfflineMapLimits`.

## Style, pour `routeMapStyle`

Ne pas ajouter de source raster distante quand une archive régionale couvre la caméra. Appeler `RegionalMapStyle.json(fichier.absolutePath, segments, attribution)`.

Le JSON est un style MapLibre 8 :

- source `regional`, type `vector`, url `pmtiles://file://...`
- couches `water`, `roads`, `paths` (`source-layer` du même nom), `places`
- source `route` en GeoJSON, couches `route-halo` puis `route-line` après les chemins
- pas de `glyphs`, pas de sprite, pas d'URL http

`RegionalMapStore.readyCovering(point)` renvoie les slugs prêts dont la boîte contient le point. Une région non téléchargée n'est pas dessinée. Deux archives ne sont pas reliées. Le paquet IGN français reste l'autre famille : ce prédicat ne le consulte pas.

Point d'insertion : `app-ui/.../MapLibreRouteRenderer.kt`, fonction `routeMapStyle`, à la place du bloc `if (local)` qui met aujourd'hui le GeoJSON `.omap` dans la source `offline`, quand l'archive régionale est prête. Garder les sources de trace, de position et de mesures déjà au-dessus. Ne pas modifier ce fichier tant que le SDK Android n'a pas recompilé l'écran : il n'est pas touché ici.

## Sources exécutées

Deux extraits bruts `https://api.openstreetmap.org/api/0.6/map`, User-Agent `ProgrammeSport/0.5.0`, le 2026-10-23. Ce n'est pas un serveur de tuiles.

| Archive | Boîte (ouest, sud, est, nord) | Date OSM la plus récente dans l'extrait | Contenu retenu |
|---|---|---|---|
| `it-courmayeur` | 6.93, 45.79, 7.04, 45.85 | 2026-10-15T20:21:10Z | routes, chemins, cours d'eau, sommets, refuges, points d'eau |
| `nz-aoraki` | 170.04, -43.76, 170.16, -43.69 | 2026-08-14T01:16:44Z | village, Hooker Valley, routes, chemins, sommets de la boîte |

Licence des données : ODbL 1.0, © contributeurs OpenStreetMap. L'archive produite reste sous ODbL. Le code de lecture ne l'est pas. Attribution affichable : `© contributeurs OpenStreetMap`.

Le sommet Aoraki / Mount Cook (environ -43,595, 170,142) est au nord de la boîte préparée. Il n'est pas dans l'archive et la couverture le dit absent. Les sommets de la boîte, dont Mount Wakefield, y sont. Chamonix et Zermatt ne sont pas dans l'archive italienne : aucune continuité France–Italie–Suisse n'est simulée.

Méthode : `tools/regional-map/compact_osm.py` réduit un `.osm` de l'API aux lignes et aux lieux, sans noms d'éditeurs OSM. Les JSON réduits sont dans `engine-core/src/test/resources/regional/`. Les zooms écrits sont 12, 13 et 14, tuiles MVT gzip, répertoire PMTiles gzip, sans feuilles.

Geofabrik `italy/nord-ovest` fait environ 593 Mio et `new-zealand` environ 405 Mio. Ils n'ont pas été téléchargés : pas d'outil de découpe PBF dans cet environnement. L'extrait API, borné, est la donnée réellement convertie.

## Ce qui a été exécuté

Tests JVM `:engine-core:test --tests com.programmesport.regional.RegionalMapTest`.

Pas de SDK Android (`ANDROID_HOME` vide). `:app-ui` n'a pas été compilé. Aucun rendu MapLibre, aucun mode avion sur appareil, aucun zoom tactile. Un test qui relit les tuiles ne prouve pas les pixels.

Les tests relisent le fichier après publication, par plages, et retrouvent des noms réels à trois zooms : Viale Monte Bianco ou Traforo del Monte Bianco, Strada del Villair, Hooker Valley Track, Mount Cook Road ou Tasman Valley Road, Mount Wakefield, Rifugio Pavillon. Un point d'eau sans tag `drinking_water=yes|no` ne devient pas potable. Un refuge n'est pas déclaré ouvert. Les phrases de limite sont dans les métadonnées. Un remplacement dont le renommage est coupé après mise de côté de l'archive valide la retrouve `READY`, avec le même hash, sans laisser `previous.pmtiles`.

Archives produites par ce test : Courmayeur 263 758 octets, Aoraki / Mount Cook 149 352 octets. Elles tiennent en mémoire JVM. Le plafond proposé de 128 Mio n'a pas été atteint. Ce n'est pas une mesure de RAM sur téléphone.

## Limites

- Carte présente ≠ itinéraire hors ligne.
- Relief connu ≠ chemin praticable.
- Point d'eau cartographié ≠ potabilité, sauf tag `drinking_water` yes ou no, et même alors ce n'est pas une analyse.
- Refuge cartographié ≠ ouvert.
- Boîte préparée ≠ tous les chemins du terrain.
- Pas de glyphes : les noms sont dans les tuiles, pas dessinés, pour ne pas appeler un serveur de polices.
- Pas de réseau dans le lecteur. Le style testé ne contient pas d'URL http.
