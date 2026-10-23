# Archives régionales réelles — 23 octobre 2026

Branche : `grok/regional-map-android-20261023`.
Le raccord Android intégré par Codex reste `6ed0b11e` sur `codex/studio-coach-20261020`. Il n'est pas recopié ici. Les plafonds de l'application ne sont pas modifiés : 64 Mio par archive, 256 Mio et 20 zones partagés avec les cartes IGN.

## Produire une autre région

```
tools/regional-map/from_geofabrik.sh fr-queyras
tools/regional-map/from_geofabrik.sh it-courmayeur-vallees
tools/regional-map/from_geofabrik.sh nz-aoraki-hooker
```

Le script télécharge un seul extrait Geofabrik (ODbL, © contributeurs OpenStreetMap), le lit localement, et n'appelle aucun serveur de tuiles. Le cache PBF est `REGIONAL_SRC` (défaut `/tmp/regional-src`). Une autre boîte s'ajoute dans `REGIONS` de `tools/regional-map/build_region.py` : URL Geofabrik, emprise ouest-sud-est-nord, deux noms qui doivent vraiment exister.

Le lecteur Kotlin coupe chaque trait sur les dalles qu'il traverse, avec un ourlet, et ne relie pas deux bouts séparés par un trou. La simplification dépend du zoom (environ 28 m au zoom 12, 0,8 m au zoom 17). Les sentiers sans nom et les escaliers n'entrent qu'à partir du zoom 15. Les pistes et les sentiers nommés sont là dès le zoom 12. Aucune altitude, courbe ou cotation n'est ajoutée.

Si l'archive dépasse 64 Mio, 200 000 entrées, ou aurait besoin d'un index à feuilles, la commande s'arrête. Ces limites sont celles du lecteur intégré. Elles ne sont pas relevées.

## Archives livrées

Fichiers dans `regional-archives/`. Le slug est dans les métadonnées PMTiles, pas dans le nom du fichier. Licence ODbL 1.0. Attribution : © contributeurs OpenStreetMap.

| Archive | Emprise ouest, sud, est, nord | Zooms | Taille | Empreinte SHA-256 | Source Geofabrik | Date OSM la plus récente dans l'emprise |
|---|---|---|---|---|---|---|
| `fr-queyras.pmtiles` | 6.60, 44.52, 7.10, 44.92 | 12–17 | 6 455 497 octets | `f440288ddc7af0baa60443f12549749a22309f754cbea5974a60d6fdf742e18d` | `provence-alpes-cote-d-azur-261022.osm.pbf` | 2026-10-22T20:21:10Z |
| `it-courmayeur-vallees.pmtiles` | 6.78, 45.73, 7.08, 45.90 | 12–17 | 1 610 586 octets | `41ec73296894246e12e82d088d400976cb2db800ac2ac224676d6f5e3001a3e8` | `nord-ovest-261022.osm.pbf` | 2026-10-22T20:18:35Z |
| `nz-aoraki-hooker.pmtiles` | 170.02, −43.78, 170.25, −43.55 | 12–17 | 631 380 octets | `5bcca087e5471c3e0e2898ab56d850bd8fd62fdb4a72274d8bdaacf2f4afde7d` | `new-zealand-261022.osm.pbf` | 2026-10-22T20:17:14Z |

Lecture par le lecteur du dépôt, pas un nouvel émulateur : index racine, `runLength` positif, MVT gzip, et les noms Guillestre, Ceillac, Courmayeur, Val Ferret, Hooker, Mount Cook sont dans les dalles.

Contenu retenu : routes, pistes, sentiers, cours d'eau (`river`, `stream`, `canal`), sommets, refuges, points d'eau, villes, villages et hameaux. Queyras : 7 314 routes, 8 806 chemins, 1 773 cours d'eau, 621 lieux. Courmayeur : 1 288 routes, 1 864 chemins, 612 cours d'eau, 423 lieux. Aoraki : 175 routes, 220 chemins, 498 cours d'eau, 136 lieux.

## Ce que ça change par rapport aux fixtures

Les deux boîtes de démonstration faisaient quelques kilomètres et s'arrêtaient au zoom 14. Ici le rectangle du Queyras couvre Guillestre, Ceillac et le haut massif, avec le zoom 17. La boîte de Courmayeur prend le bourg, le Val Vény et le Val Ferret. Celle d'Aoraki prend le village, Hooker, Tasman, et le sommet, qui était au nord de l'ancienne fixture.

Ce n'est pas le parc entier ni tous les itinéraires. C'est un rectangle. Hors de ce rectangle, l'archive ne couvre rien : Chamonix (45.92 N) reste dehors de la boîte italienne, dont le nord est 45.90. Un sentier qui sort de la marge est coupé, pas prolongé.

## Importer

Dans la carte Outdoor déjà intégrée : « Importer une archive régionale », puis choisir le fichier `.pmtiles`. Le contrôleur de Codex vérifie l'index, refuse une feuille d'index, et compte l'archive dans les 64 Mio / 256 Mio / 20 zones communs. Aucun changement du contrôleur n'est nécessaire pour dessiner les traits : MapLibre lit `maxzoom` dans l'en-tête.

Les 24 étiquettes locales de Codex sont encore choisies dans `RegionalAtlas.ZOOMS`, donc 12–14, sur une fenêtre de cinq dalles autour du centre. Les traits, eux, vont jusqu'au zoom 17. Pour que ces 24 noms suivent le zoom fin, le seul relais utile est de passer `ZOOMS` à `12..17` dans la copie Codex de `RegionalAtlas`. Leur sélecteur a déjà un centre : il ne relit pas toute la région. Ce dépôt ne change pas cette constante, parce que sa copie plus ancienne de `RegionalLabels` balaierait alors toute l'emprise.

Une carte affichée n'est pas un itinéraire hors ligne. Un refuge dessiné n'est pas un refuge ouvert. Un trait d'eau n'est pas potable.
