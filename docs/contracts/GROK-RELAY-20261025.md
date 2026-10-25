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

