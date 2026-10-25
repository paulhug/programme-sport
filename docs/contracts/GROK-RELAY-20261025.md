# Relais Grok — moteur de carte, 25 octobre 2026

Branche : `grok/carte-moteur-20261025`, partie de `cac04f18` (`claude/ux-refonte-20261025`). Codex intègre par cherry-pick. Aucun écran ici. Pas d'écriture dans `CLAUDE-WORK-RELAYS.md`.

## Lot 1 — `da66c47c`

Les archives régionales de `35f8ad3b` et le moteur PMTiles sont déjà sur cette base. Le Queyras publié a été réindexé (racine PMTiles valide, 6 456 437 octets) : le rejouer remplacerait cette archive par l'ancienne. Les commits de preuve CI, d'émulateur et de facturation Actions ne sont pas du moteur ; ils ne sont pas rejoués.

Repris de `b411cd17`, par-dessus le rendu bêta (consentement par vue, jeton `__ps_map_view`, `CachedLeg`) :

- `rasterStyleTileSize` vaut 256. L'ancienne taille `256 / densité` (85 px en ×3) faisait demander environ neuf fois plus de tuiles, et des zooms refusés au-delà de 19.
- Le repli Canvas ne demande plus qu'un zoom supplémentaire.
- Un zoom parent est préchargé. OSM : deux requêtes à la fois ; les autres fonds : six. Mémoire de session, pas de disque.
- Boucle générée : IGN 403 ou 404 → mêmes points vers `hiking-beta`. Un A → B n'est pas redirigé.

`RouteVariantTransportTest` 7/7. `MapLayersTest.overlaysUseThePublishedMatricesAndRemainAvailableAboveTheirNativeZoom` vert sur Java 21 (Robolectric `sdk = 36` refuse Java 17).

## Lot 2 — `cc749892` — état de chargement (§7.3)

`MapLoadCenter` dans `app-ui`, visible du même module (Codex n'a pas d'écran à écrire ici).

```kotlin
MapLoadCenter.state.collect { snapshot: MapLoadSnapshot -> /* localFund, neutralFund, requested, received, refused, block, reason */ }
MapLoadCenter.retries.collect { /* reinstall the style when this changes */ }
MapLoadCenter.retry()
MapLoadCenter.firstPaint(regionalCoversCenter = true) // kind "regional" | "neutral", waitedForNetwork = false
```

`MapTileBlock` : `AUCUN`, `RESEAU`, `TROP_DE_DEMANDES` (429), `REFUS_CLIENT` (autre 4xx ou tuile illisible), `SERVICE` (408 ou 5xx), `CONSENTEMENT_ABSENT`.

Le style a déjà un fond `warm-ground` (`#F0EEE5`) dessiné avant les tuiles. Si `regionalMode` et un fichier d'archive, ou un pack local, `localFund` passe à vrai sans attendre le réseau. Sinon le fond neutre est immédiat, puis les tuiles. Pas de nouvelle source. Pas de cache disque ajouté : une tuile est une position, et PROJECT-LAWS exige un consentement explicite pour la localisation. La mémoire de session (`SeenTiles`, 96 corps) reste le seul cache nouveau. Le cache disque du repli Canvas existait déjà ; ce lot ne l'étend pas.

Mesure `MapFundLoadTest`, écran 360×640 CSS (1080×1920 à densité 3) :

| | avant | après |
| --- | ---: | ---: |
| tuiles du style | 40 (tuile 85 px) | 6 (tuile 256 px) |
| zoom Canvas à la caméra 15 | 17 (×16 tuiles) | 16 (×4) |
| délai jusqu'au premier fond | attente réseau (80 ms dans le test) | neutre ou régional, sans réseau, < 1/4 de cette attente |

`retry()` remet les compteurs à zéro et incrémente `retries`. Le rendu réinstalle le style sur ce compteur.

Pas d'essai téléphone.

## Lot 3 — boucle fiable (§7.4)

Sondage IGN du 25 octobre 2026, sans clé (User-Agent `ProgrammeSport/0.5.0`) :

- `GetCapabilities` répond 200. L'opération s'appelle `route` et son URL documentée est `/route`.
- `https://data.geopf.fr/navigation/route` (GET, POST, resource `bdtopo-pgr`, `bdtopo-valhalla`, `bduni`) répond **404** `no Route matched with those values` : le routeur HTTP ne connaît pas ce chemin. Ce n'est pas un itinéraire calculé.
- `https://data.geopf.fr/navigation/itineraire` répond **404** `{"error":"Not found"}`, y compris l'exemple documenté. La requête anonyme est acceptée (en-têtes de quota + `www-authenticate: Key realm="kong"`). Ce n'est pas une clé d'application manquante. **Aucune clé n'est ajoutée.**
- Le bundle `cartes.gouv.fr` appelle encore `/navigation/itineraire` (resource par défaut `bdtopo-osrm`, absente des capabilities ; `bdtopo-valhalla` pour le piéton le plus rapide).
- Décision : `RouteMath.routeUrl` reste sur `/navigation/itineraire` (les fixtures épinglent cet URL, et `/route` ne calcule rien). Boucle générée seulement : IGN 403 ou 404, en France, hors vélo → les mêmes points vers `BicycleRoutes.hikingUrl` (`hiking-beta`). Un A → B, un circuit et le vélo ne sont pas redirigés. Hors de France, la marche et la course partent déjà vers ce profil.

Cinq orientations, indices 0 à 4. `RouteController` réserve déjà ces cinq cases : le moteur n'en demande pas douze, sinon les tests et l'écran perdent le décompte. Quand le réseau en a trois, quatre ou cinq distinctes dans la tolérance, elles sont toutes renvoyées (pas de plafond à trois). Moins de trois : une note, aucun tracé inventé.

```kotlin
try {
    val routes = service.compute(request, onlineAllowed = consentementFondsEnLigne)
} catch (error: Exception) {
    when (RouteFailure.codeOf(error)) {
        RouteFailureCode.PAS_DE_RESEAU -> { }
        RouteFailureCode.SERVICE_INDISPONIBLE -> { }
        RouteFailureCode.PAS_DE_CHEMIN_PROCHE -> { }
        RouteFailureCode.DISTANCE_INATTEIGNABLE -> { }
        RouteFailureCode.CONSENTEMENT_ABSENT -> { }
        RouteFailureCode.HORS_COUVERTURE -> { }
    }
}
```

`onlineAllowed` est le deuxième paramètre, défaut `true`, pour ne pas décaler les appels nommés de `RouteController`. `false` lève `RouteFailure(CONSENTEMENT_ABSENT)` avant tout `get`.

`MapServiceUnavailable` et `IOException` ne sont pas enveloppés (le test d'indisponibilité exige encore la classe et un seul appel). `RouteFailure.codeOf` les classe : `SERVICE_INDISPONIBLE` et `PAS_DE_RESEAU`.

| Code | Quand |
| --- | --- |
| `PAS_DE_RESEAU` | `IOException` autre que l'indisponibilité HTTP (coupure, délai). Relancée telle quelle. |
| `SERVICE_INDISPONIBLE` | `MapServiceUnavailable` (408, 429, 5xx), relancée telle quelle. Ou 403/404 France après IGN et hiking-beta. Ou 404 vélo (BRouter n'est pas borné à la France). Ou les cinq orientations interrompues par le garde-fou vélo. |
| `PAS_DE_CHEMIN_PROCHE` | HTTP 400. Géométrie qui ne revient pas au départ. Route carrossable refusée pour un trail (le message « route carrossable » / « tracé vérifié » est conservé). |
| `DISTANCE_INATTEIGNABLE` | Les cinq réponses sont hors de ±10 % et le service a répondu. Rien n'est publié. |
| `CONSENTEMENT_ABSENT` | `onlineAllowed = false`. Zéro requête. |
| `HORS_COUVERTURE` | Course ou marche hors `FranceCoverage`, et le profil hiking-beta répond 404. |

Le retour au départ est celui du service. Aucun segment droit n'est ajouté pour fermer. Une ligne ouverte devient `PAS_DE_CHEMIN_PROCHE`.

Limite assumée : si l'ajustement de distance meurt (429, 5xx, coupure) après une première boucle mesurée, cette boucle déjà calculée reste proposée, même hors ±10 %. Sa note dit que la distance n'est pas atteinte, et la note d'interruption aussi. Ce n'est pas présenté comme une distance retenue dans la tolérance. Les autres orientations ne sont pas demandées.

`RouteLoopFailureTest` : 11 tests, course / marche / vélo, France et étranger, un test par code. `RouteVariantTransportTest` 7/7, `MapHttpTest` 12/12, `RouteControllerTest` 16/16, `RouteServiceTest` (app-ui) 4/4. Pas d'essai téléphone. Pas d'APK.

## Lot 4 — itinéraires réellement obtenus

Sondage du 25 octobre 2026, identifiant `ProgrammeSport/0.5.0`, sans clé. Les lots 1 à 3 ne sont pas repris.

### Fonds

| Demande | Réponse |
| --- | --- |
| OSM `14/8299/5636` avec l'identifiant de l'app | HTTP 200, PNG 256×256, 45 638 octets, 46 ms, carte (Marais) |
| La même tuile sans identifiant, ou `User-Agent: okhttp/4.12.0` | HTTP 200 aussi, mais 6 987 octets : toujours la même image « Access blocked », zooms 12 et 14. SHA-256 `b02c44252dac5a5e820ecef1e9bf9200e9407c042df668a466a1aa81a9ecca7a` |
| IGN `PLANIGNV2`, même dalle | HTTP 200, PNG, 88 556 octets, 0,56 s |

`MapTileHttp` envoie déjà l'identifiant. Si le corps est cette image, il est remplacé par un refus 403 avant MapLibre et avant le cache de session. Ce n'est pas une tuile illisible au sens des dimensions : c'est un avis de politique servi en HTTP 200.

Le fond `warm-ground` (`#F0EEE5`) reste immédiat et n'est pas une carte. Une carte géographique, c'est une tuile IGN ou OSM dont le corps n'est pas cette image.

Codex : `MapTileBlock.REFUS_CLIENT` avec la raison `403` sur OSM peut être cet avis. Le bouton Réessayer déjà branché relance le style. Aucun nouveau fournisseur, aucun cache disque de tuiles.

### Itinéraires

IGN, le 25 octobre, toujours sans calcul : `/navigation/itineraire` répond `{"error":"Not found"}` ; `https://data.geopf.fr/route` et `/navigation/route` répondent `no Route matched with those values`. La page d'aide du 14 septembre 2026 cite encore `/itineraire` et `bdtopo-osrm`, qui n'est plus dans les capabilities. Aucune clé n'est ajoutée.

Ce qui répond :

- Géocodage `Ceillac` : HTTP 200.
- Altitude `ign_rge_alti_wld`, deux points à Paris : HTTP 200, 36,76 m et 42,33 m.
- BRouter `hiking-beta`, boucle de 5 km, départ 48,8674 / 2,3637, graine 0 : HTTP 200 en 0,79 s, **4 924 m** (1,5 % sous la cible), 397 points, retour au départ (écart 0 m ; seule l'altitude des deux extrémités diffère). Corps enregistré : `connectors/src/test/resources/proof-20261025-paris-loop.json`.
- BRouter `trekking`, A → B 48,8674,2,3637 → 48,8720,2,3700 : HTTP 200, **897 m**, aucune étiquette `bicycle=no`. Corps : `proof-20261025-paris-bike.json`.

Le contrôle de qualité écartait la boucle de 4 924 m : un demi-tour de 558 m pour atteindre un point de recherche, pas une étape choisie par la personne. Pour une boucle générée seulement, la limite passe à `max(250 m, 15 % du tracé)`. Un aller-retour qui constitue le parcours reste refusé. Un A → B garde l'ancienne limite (`max(60 m, 1,5 %)`). La note « segments parcourus à nouveau » reste quand il y en a plus de 30 m.

A → B à pied ou en course, en France : IGN 403 ou 404 déclenche **une** demande `hiking-beta` sur les mêmes points. La seconde sonde IGN (importance 6) n'est pas renvoyée au même endpoint mort. La note du parcours le dit. Le vélo n'est pas redirigé vers la marche. Les boucles générées avaient déjà ce repli.

Vélo depuis une place piétonne (Notre-Dame, même jour) : BRouter `trekking` répond, mais **441 m sur 2 210 m** portent `bicycle=no`. Le tracé n'est pas présenté. Le message donne ces mètres. Aucune autre ligne n'est inventée. Un départ sur une rue (la preuve de 897 m) passe.

`LiveServiceProofTest` lit ces corps enregistrés, sans réseau. `RouteItineraryTest`, `TravelModeTest`, `RouteTerrainTest`, `OpenDataReplayTest` restent verts.

### Ce que Codex reçoit

Rien de nouveau à appeler pour les codes du lot 3. En plus :

- Un A → B France à pied peut avoir la source BRouter et la note « Le calcul IGN de cet itinéraire a répondu 404 ».
- `REFUS_CLIENT` / `403` sur une tuile OSM : image de politique, pas un fond. Le fond neutre ne compte pas comme une carte chargée.
- Un refus vélo dont le message contient « annoncés interdits au vélo » donne la longueur concernée. Il n'y a pas de tracé de remplacement à afficher.

### Encore sur Galaxy

Le HTTP est prouvé depuis ici, pas le rendu MapLibre, ni le GPS, ni le délai BRouter vu du téléphone. À regarder sur l'appareil : les tuiles OSM avec l'identifiant (et non l'image « Access blocked »), une boucle et un A → B obtenus par BRouter, et le message des mètres quand le départ vélo est dans une zone `bicycle=no`. Pas d'APK dans ce lot.


