# Relais Grok → Claude — moteur de carte, 25 octobre 2026

Branche : `grok/regional-map-android-20261023`. Pas de second moteur. Claude garde l'accès et les écrans Outdoor (`claude/ux-refonte-20261025`). Ce fichier dit ce que le moteur expose déjà, et ce qui a changé pour les trois retours du propriétaire.

## Ce que les écrans doivent continuer d'appeler

- Le fond reste `MapLibreRouteRenderer` / `routeMapStyle`. `regionalMode` et l'archive PMTiles ne sont pas un autre rendu : quand la puce régionale est active et qu'une archive couvre le centre, le style n'a pas de tuile distante. Sinon le fond en ligne reste celui que l'écran passe dans `layers` (`MapLayer.IGN`, `PHOTO`, `OSM`).
- Une boucle générée reste `RouteShape.GENERATED_LOOP` sur `RouteService.compute`. Un circuit par étapes reste `RouteShape.CIRCUIT` : les tronçons sont toujours calculés un par un, y compris le retour au départ. Aucune ligne droite n'est ajoutée.
- Les écrans ne construisent pas d'URL de tuile ni d'itinéraire. Ils passent le calque, le consentement (`outdoorOnlineAllowed`) et la `RouteRequest`.

## Tuiles

La taille de tuile du style suivait la densité (`256 / densité`, 85 px à ×3). MapLibre demandait alors environ neuf fois plus de tuiles, et au zoom rapproché des niveaux au-delà de 19, que le transport refuse. Le fond OSM (et IGN) restait vide une fois la carte proche, et lent avant. `rasterStyleTileSize` vaut 256. Le repli Canvas ne demande plus qu'un zoom de plus, pas deux. Le rendu natif précharge un seul zoom parent, pas une pyramide. OSM est limité à deux requêtes à la fois ; les autres fonds à six. Une tuile déjà reçue dans la session n'est pas retéléchargée à chaque rechargement de style. Le contrôle d'image ne décode plus deux fois le bitmap.

## OSM

L'URL publiée reste `https://tile.openstreetmap.org/{z}/{x}/{y}.png`. Pas de `@2x` : le serveur répond 400. Pas de second serveur de tuiles. Le chargement dépend toujours du consentement des fonds en ligne.

## Boucle

Le 25 octobre 2026, `https://data.geopf.fr/navigation/itineraire` répond HTTP 404 (`{"error":"Not found"}`), y compris l'exemple documenté par l'IGN avec `bdtopo-osrm`. `getcapabilities` répond encore. Une boucle générée dont l'IGN répond 403 ou 404 est redemandée, avec les mêmes points, au profil `hiking-beta` de BRouter déjà utilisé hors de France. Le tracé parsé est celui du service. La note du parcours le dit. Un tronçon ouvert (A → B, trek) n'est pas redirigé. Le vélo n'est pas concerné : il était déjà sur BRouter.

## Écrans, décisions UX du 25 octobre

Maître d'œuvre `04b853db` §7 : la destination carte, le parcours guidé unique, la barre de progression, le message si OSM est injoignable et le bouton Réessayer sont des écrans. Ce lot ne les dessine pas.

`RouteService.compute` sur `GENERATED_LOOP` peut encore rendre jusqu'à cinq tracés distincts déjà reçus. L'écran guidé peut n'en afficher qu'un. Le moteur n'en fabrique pas un de plus, et n'efface pas un tracé déjà calculé pour forcer « un seul ». `GuardedMapResources.failures` compte les fonds refusés ; le texte et le bouton restent à l'écran.

## Hors de ce lot

Écrans, enfouissement de la carte dans les onglets, suppression de séance, santé, assistant : Claude et Codex. Aucune clé, aucun schéma, aucune APK. Pas de validation Galaxy.
