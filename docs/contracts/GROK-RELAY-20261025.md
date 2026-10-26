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

## Lot 5 — parcours longs, Queyras, étapes

Sondage du 25 octobre 2026, même identifiant, sans clé. Les appels IGN `/navigation/itineraire` du lot 4 ne sont pas rejoués : ils répondaient 404. Les boucles et les A → B à pied partent donc, dans ces preuves, vers `hiking-beta`, qui est le repli déjà en place. Une seule orientation de boucle (graine 0, variante 0) plus son ajustement d'échelle : le moteur en demanderait jusqu'à cinq, ce lot ne les a pas toutes appelées. Aucune géométrie n'est inventée. Rien ici n'est une autorisation de passage, un avis météo, ni une difficulté de sentier.

Départs géocodés le même jour (`data.geopf.fr/geocodage/search`, HTTP 200) :

| Lieu demandé | Point retenu |
| --- | --- |
| Pont de la Citadelle, Lille | 50,638075 / 3,050895 |
| Citadelle, Lille (le géocodeur renvoie le cours d'eau de ce nom, pas une porte) | 50,641191 / 3,043524 |
| Gare de Lille Flandres | 50,635855 / 3,072115 |
| Cour d'appel de Douai | 50,370265 / 3,078166 |
| Arras, lieu-dit habité | 50,288515 / 2,771389 |
| Amiens, commune | 49,893625 / 2,292993 |
| Guillestre, lieu-dit habité (pas le centroïde de la commune) | 44,660287 / 6,651105 |
| Mairie de Ceillac | 44,668255 / 6,778101 |

### Lille, course

| Demande | Service | HTTP | Géométrie | Décision |
| --- | --- | --- | --- | --- |
| Boucle 12 km, départ Citadelle, échelle 1 | BRouter `hiking-beta` | 200 en 0,63 s | 13 940 m, fermée, 655 points | Hors ±10 % (16 %). Le moteur ajuste. Corps non archivé : il n'est pas publié. |
| Même demande, échelle 12 000/13 940 | idem | 200 en 0,62 s | **11 883 m** (−1,0 %), fermée, 558 points | Publiée. `proof-20261025-lille-loop-12.json` |
| Boucle 28 km, échelle 1 | idem | 200 en 0,77 s | 32 994 m, fermée | Hors ±10 % (18 %). Non archivée. |
| Même demande, échelle 28 000/32 994 | idem | 200 en 0,81 s | **28 826 m** (+3,0 %), fermée, 1 292 points | Publiée. `proof-20261025-lille-loop-28.json` |
| Boucle 12 km depuis le pont | idem | 200 en 0,63 s | 13 180 m, fermée, dont **8 m** de `cycleway` avec `foot=no` | **Refusée en entier.** `proof-20261025-lille-foot-ban.json` |

Les deux boucles publiées disent la voirie, les escaliers (11 m puis 41 m) et, pour la courte, 268 m étiquetés `proposed` plus 52 m `access=private` avec `foot=yes`. La part de voie à pied OSM (path, footway, pedestrian) reste sous 50 %. Ce n'est pas un sentier. En mode trail, la nature la plus longue est une route : `carriageTrailRefused` retire l'affichage. En course, la même géométrie reste proposée, avec ces notes. Le dénivelé IGN n'est pas demandé pour une boucle qui n'est pas en mode côtes : `ascentM` reste nul. Le GPX de ces boucles n'a ni `<time>` ni `<ele>`.

Le refus du pont nomme maintenant les mètres, comme le vélo : « 8 m sont annoncés interdits à pied (étiquette foot). Il n'est pas présenté. » Aucun autre tracé n'est fabriqué.

### Mêmes lieux, modes différents

Guillestre → Ceillac.

| Mode | Profil | HTTP | Distance | Ce que dit le tracé |
| --- | --- | --- | --- | --- |
| Marche | `hiking-beta` | 200 en 0,47 s | **13 714 m**, 748 points, non fermé | Surtout `track` (piste / route empierrée, environ 9,4 km), puis `path` (environ 2,6 km) et de la voirie. `sac_scale=hiking` sur 269 m, `mountain_hiking` sur 5 m. Ce n'est pas un sentier de montagne et ce n'est pas une difficulté. |
| Course trail | le même URL | — | la même géométrie | La note « majorité de chemins non confirmée » s'ajoute. La classe la plus longue est la piste, pas la route : le tracé n'est pas retiré, et il ne doit pas être intitulé sentier. |
| Vélo `trekking` | autre URL | 200 en 0,47 s | **12 960 m**, 689 points | Que de la voirie (`tertiary`, `secondary`, `unclassified`, `residential`). Aucun `bicycle=no`. Ce n'est pas le chemin à pied. |

L'IGN, s'il répondait, enverrait des contraintes différentes (importance 6 pour la marche et le trail, sentiers bannis pour la course route). `hiking-beta` n'a pas ces paramètres : l'URL de repli est le même pour la marche, la course et le trail. La distinction se fait après coup, sur les étiquettes OSM réellement reçues. Aucun profil supplémentaire n'est ajouté.

Relief de la marche : 180 échantillons, ressource `ign_rge_alti_wld`, HTTP 200 en 0,84 s, de 1 012 m à 1 656 m, dénivelé positif **970 m** avec l'hystérésis de 3 m. Le profil BRouter sur les mêmes échantillons donne 984 m (écart moyen 0,6 m). L'altitude du profil de marche n'est toujours pas recopiée sur les points. Le GPX publié n'a donc pas d'`<ele>` : le relief est `elevationProfile`, pas une altitude inventée sur chaque sommet. Ce 970 m est une estimation de grille, pas un dénivelé de sentier certifié. Corps : `proof-20261025-queyras-walk.json`, `proof-20261025-queyras-alti.json`, `proof-20261025-queyras-bike.json`.

### Étapes vélo et longue distance

| Demande | Profil | HTTP | Résultat |
| --- | --- | --- | --- |
| Lille-Flandres → Douai | `trekking` | 200 en 0,98 s | **36 154 m**, 1 336 points, aucun `bicycle=no`. Publié. |
| Douai → Arras | `trekking` | 200 en 0,61 s | **28 921 m**, 882 points, aucun `bicycle=no`. Publié. |
| Les deux ensemble | — | — | **65 075 m**. Les accès calculés se touchent (écart 0 m). Aucune liaison n'est dessinée. |
| Lille-Flandres → Amiens | `trekking` | 200 en 1,7 s | 119 508 m, 3 066 points, mais **84 m** de `path` avec `bicycle=no` (vers 50,55 / 2,92). **Refusé en entier.** |
| La même paire | `fastbike-verylowtraffic` | 200 en 3,1 s | 122 758 m, 3 389 points, mais **11 m** de `residential` avec `bicycle=use_sidepath` (vers 50,43 / 2,82). **Refusé en entier.** |

Les deux refus tiennent dans le plafond (400 km calculés, 20 000 points). Ce n'est pas le plafond qui bloque : c'est l'interdiction, même courte. Aucun contournement n'est inventé. `use_sidepath` reste un refus du tracé entier, comme au lot 4. Une ancienne fixture de test parse encore un vélo de 210 km **lorsque le corps n'a aucune étiquette interdite** ; le trajet Lille → Amiens du jour n'est pas dans ce cas.

Déplacer l'arrivée Arras ne redemande pas Lille → Douai : la première étape reste en cache de session. L'étape changée part au réseau. L'ancien trek assemblé ne reste pas publiable (`RouteFreshness`). Si l'altitude IGN échoue, `ascentM` et les altitudes de points sont effacés : le profil du routeur n'est pas affiché comme relief. La note « Profil altimétrique indisponible » reste. Le GPX de l'étape assemblée n'a ni `<time>` ni `<ele>`. Un parse brut du vélo, lui, garde le Z du routeur et le dit : ce n'est pas l'IGN.

### Ce que Codex reçoit

Pas de nouvelle signature. `compute` est inchangé. En plus des notes du lot 4 :

- Un refus à pied peut maintenant dire « N m sont annoncés interdits à pied (étiquette foot). Il n'est pas présenté. » Rien à dessiner à la place.
- Une réponse `hiking-beta` peut avoir `trailShare` et les mêmes phrases de voirie / route empierrée que l'IGN, plus des mètres d'escaliers, de voies `proposed`, et d'`access=private` laissé passer par `foot`. Le mode trail ajoute « La majorité de chemins souhaitée n'est pas confirmée » quand la part à pied est sous 50 %. `carriageTrailRefused` existait déjà.
- Un vélo dont les points ont une altitude de profil porte « L'altitude des points vient du profil de routage, pas du relief IGN ». Si l'appel IGN échoue ensuite, ces altitudes ne sont pas dans le parcours publié.
- `RouteMath.gpx` n'écrit toujours pas d'heure de passage. L'export v2 non plus sur les `trkpt` : un `<time>` de métadonnée n'existe que si l'appelant fournit `exportedAtMillis`, et c'est la date du fichier, pas un horaire de course.

### Limites ouvertes

- Les cinq orientations d'une boucle n'ont pas été toutes demandées. Une orientation a suffi, après un ajustement d'échelle, à Lille.
- Tant que l'IGN itinéraire répond 404, marche, course et trail partagent `hiking-beta`. Les contraintes IGN (importance 6, sentiers exclus de la course route) ne sont pas exprimables sur ce profil.
- Une boucle qui n'est pas en mode côtes n'a pas de dénivelé IGN.
- Le GPX ne recopie pas `elevationProfile` sur les sommets : pas d'interpolation.
- Lille → Amiens, les deux profils vélo autorisés, est calculable et non publiable à cause de 84 m ou 11 m interdits. Le moteur de ce lot ne cherche pas une troisième variante. Le lot 6 le fait, sans relâcher ces deux refus.
- `track` OSM est lu comme la classe déjà nommée « route empierrée ». Ce n'est pas une nouvelle taxonomie, et ce n'est pas un sentier.
- Aucune de ces lignes n'est sûre parce qu'elle est calculable.

### Encore sur Galaxy

Le HTTP est prouvé depuis ici. Pas le rendu MapLibre, pas le GPS, pas le délai BRouter vu du téléphone. À regarder sur l'appareil : une boucle d'environ 12 km et une d'environ 29 km autour de la Citadelle de Lille, le message des 8 m si le départ est le pont, Guillestre → Ceillac en marche (piste, pas sentier) et à vélo (route différente), le refus Lille → Amiens qui nomme les mètres, et un GPX sans heure de passage. Pas d'APK dans ce lot.

## Lot 6 — alternative après un refus démontré

HEAD vérifiés avant ce lot, le 26 octobre 2026 : `grok/carte-moteur-20261025` = `d70dbad8bc959bb80211eeeed71b472b511757ec` ; `claude/ux-refonte-20261025` = `ad66e482037a17223ef6211185eb006355047f1a`. `compute` ne change pas de signature. Aucun écran, aucune clé, aucune permission.

Le parse ne change pas de règle. `bicycle=no`, `bicycle=private`, `bicycle=dismount`, `bicycle=use_sidepath`, `foot=no`, `foot=private`, la voirie incompatible pour un trail (`carriageTrailRefused`) et un segment incomplet ou discontinu refusent toujours. Onze mètres interdits ne deviennent pas onze mètres autorisés.

Après un refus dont le message dit « N m sont annoncés interdits » (N > 0), `RouteAlternativeSearch` peut demander au plus **3** calculs de plus pour tout `compute`, 12 s chacun, budget 20 s pour cette phase. Délai, 429 ou 5xx : la recherche s'arrête. Pas de second essai de la même URL. Pas de `alternativeidx` 2 ni 3 (non sondés). Pas de profil `mtb`, `shortest`, voiture, ni `hiking-mountain`.

Ordre, et on s'arrête au premier corps qui passe les contrôles déjà en place :

1. Alternative du service : le même profil, `alternativeidx=1`. Paramètre documenté par BRouter (`ServerHandler`, valeurs 0 à 3). Vérifié le 26 octobre : Paris 48,8674 / 2,3637 → 48,8720 / 2,3700 passe de 897 m (`brouter_trekking_0`) à 921 m (`brouter_trekking_1`), géométries distinctes, aucun `bicycle` interdit.
2. Vélo seulement : l'autre profil déjà utilisé par ce moteur (`trekking` ↔ `fastbike-verylowtraffic`). La marche n'a pas de second profil : `hiking` a répondu vide le 20 octobre, et `hiking-mountain` n'a pas été sondé.
3. Un seul recalcul du profil refusé, avec `nogos` (paramètre documenté : `lon,lat,rayon` en mètres). Le centre est le milieu du tronçon refusé dans les messages BRouter, pas un point inventé. Rayon = moitié de la longueur étiquetée + 18 m, borné de 25 à 80 m, au plus 4 cercles. Ce n'est pas un point de passage libre : aucun via n'est ajouté, parce qu'aucun sommet hors du tronçon interdit n'était déjà calculé pour le justifier.

### Obtenu

| Cas | Ce qui a été refusé | Ce qui est publié | Preuve |
| --- | --- | --- | --- |
| Lille-Flandres → Amiens, vélo, profil `trekking` | 84 m de `path` `bicycle=no` (50,546072 / 2,920172) | `alternativeidx=1`, **123 789 m**, 3 226 points, 0 m interdit au vélo. Écart d'environ 11 km avec le tracé refusé. Départ et arrivée à moins de 6 m. | `proof-20261026-lille-amiens-trekking-alt1.json` |
| Le même couple, si l'alternative du service et l'autre profil sont encore interdits | 84 m puis 11 m `use_sidepath` | `nogos=2.920172,50.546072,60`, **121 388 m**, 0 m `bicycle` interdit. Des `foot=no` de piste cyclable restent : ils n'interdisent pas le vélo. | `proof-20261026-lille-amiens-trekking-nogo84.json` |
| Boucle 12 km, départ pont de la Citadelle, course | 8 m `foot=no`. L'alternative du service fait **5 m** et n'est pas publiée. L'orientation 1 des cinq déjà prévues fait encore 8 m. | `nogos=3.052959,50.643140,25` sur la même forme, **13 187 m**, fermée, 0 m `foot` interdit. Dans la tolérance de ±10 %. | `proof-20261026-pont-nogo.json`, `proof-20261026-pont-alt1.json`, `proof-20261026-pont-v1.json` |

Le cas vivant Lille → Amiens s'arrête à la ligne 1 : le moteur ne demande pas le second profil ni le nogo quand `alternativeidx=1` est propre. La ligne 2 est couverte par le test qui rejoue les corps refusés avant le nogo.

### Impossible, et le refus reste explicite

- Les deux corps du 25 octobre restent refusés : 84 m (`trekking`) et 11 m (`fastbike-verylowtraffic`).
- Si les trois demandes suivantes renvoient encore un de ces corps, rien n'est publié. Le message commence par « Aucune alternative autorisée », cite les mètres, et finit par « Aucun tracé n'est inventé. »
- Les 5 m du pont et les 8 m du pont ne sont pas publiés.
- Un premier tracé déjà propre (Paris, 897 m) n'ouvre aucune demande supplémentaire.
- Une réponse trail dont la nature la plus longue est une route carrossable n'est pas affichée, même si elle sort d'une alternative.

### Ce que Codex reçoit

Pas de nouvelle signature, pas de nouveau code d'échec. Une géométrie publiée peut maintenant être le second ou le troisième calcul BRouter. Ses notes contiennent « Le premier calcul n'est pas présenté », « Ces mètres ne sont pas réécrits comme autorisés », « Alternative retenue » et « Ce n'est pas une autorisation de passage. » S'il n'y a rien à dessiner, le message de tronçon ou de boucle contient « Aucune alternative autorisée » et les mètres. Ne pas dessiner le corps refusé à côté.

`RouteAlternativeSearchTest` : 7/7, sans réseau. `OpenDataReplayTest`, `TravelModeTest`, `RouteVariantSearchTest` et `RouteItineraryTest` restent verts. Le module `connectors` n'a pas été compilé ici : pas de SDK Android. Les URL par défaut (`alternativeidx=0`, sans `nogos`) sont inchangées.

### Limites

- `alternativeidx` 2 et 3 non demandés.
- Le nogo de 60 m (vélo, 84 m) et celui de 25 m (pied, 8 m) sont ceux qui ont répondu. Le rayon moteur pour 84 m est 60 m ; pour 8 m et 11 m il tombe au plancher de 25 m.
- Une boucle dont l'alternative dépasse 8 % d'écart peut encore lancer l'ajustement d'échelle déjà en place. Ça compte dans le plafond de 3 si le nouveau primaire est lui aussi un refus d'accès.
- Rien ici n'est une autorisation de passage, un avis de trafic, ni une difficulté.




