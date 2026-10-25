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

## Lot 2 — état de chargement (§7.3)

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
