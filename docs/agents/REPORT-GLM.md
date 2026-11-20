# Rapport GLM — module « Relief et 3D » téléchargeable par région

Branche : `glm/module-relief` (créée depuis `origin/claude/sharp-knuth-ox64hf` @ `18c712fa0`).
Date : 20 novembre 2026.

## Fait

1. **`engine-core/src/main/kotlin/com/programmesport/regional/DemModulePlan.kt`** (nouveau)
   - `DemModulePlan.plan(bounds: MapBounds, maxZoom: Int = 12)` : pyramide complète z0..maxZoom
     couvrant l'emprise (même maths slippy que `RegionalVectorDownloadPlan`), `tileCount`,
     `estimatedBytes` (≈ 90 Ko = 92 160 octets par tuile), `maximumNoticeFr`.
   - Refus au-delà de **1,5 Go estimés** (`MAX_MODULE_BYTES = 1_500_000_000`) ou de
     **60 000 tuiles** (`MAX_TILES`), messages français clairs avec l'estimation réelle
     (« Zone trop étendue : environ X,X Go … 1,5 Go maximum. Réduisez la zone ou le niveau de détail. »).
   - Refus des emprises invalides (antiméridien, NaN, hors Mercator) et de maxZoom > 15
     (la source Terrarium admise par `MapNetworkPolicy.terrainTile` s'arrête à z15).

2. **`engine-core/src/main/kotlin/com/programmesport/regional/DemModuleDownloader.kt`** (nouveau)
   - Sur le modèle de `RegionalVectorDownloader` : **aucun client HTTP dans engine-core**,
     `fetch(tile, maximumResponseBytes)` fourni par l'appelant ; action explicite exigée
     avant toute requête ; `checkActive()` **avant chaque tuile** (et après chaque fetch,
     avant assemblage et avant publication).
   - Spool par tuile dans `stagingRoot/<slug>/z-x-y.png` (écriture `.partial` + renommage :
     un fichier `.png` final est toujours complet). **Reprise après coupure : les tuiles
     déjà écrites sont sautées** sans nouvelle requête. Un marqueur `plan.json` vide le
     staging si le plan (emprise, zoom, compte) change pour le même slug.
   - Archive PMTiles **raster PNG** (type 2, compression tuiles « aucune ») construite en
     flux par `PmTiles.buildRasterToFile` dans le staging, relue en entier
     (`validate(TILE_PNG)`), puis **publiée atomiquement** (copie + `ATOMIC_MOVE` dans le
     répertoire des modules, remplacement ou fallback `renameTo`).
   - Vérification signature PNG, plafonds réels alignés sur le plan (tuile ≤ 2 Mio, spool
     ≤ 1,495 Go, archive publiée ≤ 1,5 Go) ; métadonnées honnêtes (attribution Terrain
     Tiles/Mapzen/AWS Open Data, `dataDateKind=source-date-unknown`, date de téléchargement).
   - `installed()` : modules publiés relus depuis l'en-tête PMTiles + métadonnées (le slug
     des métadonnées doit concorder avec le nom de fichier). `delete(slug)` : retrait explicite.

3. **`engine-core/src/main/kotlin/com/programmesport/regional/DemModuleSource.kt`** (nouveau)
   - `InstalledDem` (slug, emprise, min/max zoom, fichier) et la **fonction pure**
     `demSourceFor(viewport, installed): String?` → `"pmtiles://<chemin absolu>"` si un
     module **couvre toute la vue**, sinon `null` (couverture partielle = null, liste
     vide = null, viewport invalide = null). Aucune lecture disque, aucun branchement carte :
     c'est la seule surface exposée pour Claude.

4. **`PmTiles.kt` modifié (compatibilité conservée)**
   - Ajouts : `TILE_PNG = 2`, `COMPRESSION_NONE = 1`, `buildRasterToFile(...)` (écriture en
     flux pour archives raster, plafonds passés par l'appelant), `headerBytes` et
     `validate` prennent `tileType`/`tileCompression` **en paramètres par défaut**
     (`TILE_MVT`/`GZIP`) — tous les appelants existants (tests compris) sont inchangés et
     vérifient toujours `TILE_MVT` ; `RegionalMapStore` reste exclusivement vectoriel.

5. **Tests** (`engine-core/src/test/kotlin/com/programmesport/regional/`)
   - `DemModulePlanTest` : pyramide de Chamonix (6,80/45,85/6,95/45,98) = 24 tuiles
     (z10 : 1 tuile `10/531/364`, z11 : 4, z12 : 9 — comptes vérifiés par un calcul slippy
     indépendant du code) ; Alpes acceptées (8 235 tuiles ≈ 0,76 Go) ; France refusée
     (3,7 Go estimés, message « 1,5 Go ») ; Europe refusée ; emprises/zooms invalides refusés.
   - `DemModuleDownloaderTest` (6) : action explicite exigée (zéro fetch) ; module publié
     **relu tuile par tuile identique aux octets fournis** (en-tête PNG, compression none,
     bornes, 24 tuiles) + `demSourceFor` couverture ; **reprise après coupure réseau**
     (6 tuiles spoolées, seules les 18 manquantes sont retéléchargées, archive complète) ;
     annulation via `checkActive` (rien publié, spool conservé, reprise termine) ; changement
     de plan pour un même slug → staging vidé et tout retéléchargé ; tuile non-PNG →
     aucun module partiel publié.
   - `DemModuleSourceTest` : couverture complète → URL `pmtiles://…`, tout le reste → null,
     premier module couvrant de la liste gagne.

## Commits

- `glm/module-relief` : « Module Relief et 3D : plan, téléchargeur reprenable, source carte » (voir `git log` de la branche).

## Tests

- `./gradlew :engine-core:test --tests "*Dem*"` : **verts** (DemModuleDownloaderTest 6/6,
  DemModulePlanTest 3/3, DemModuleSourceTest 1/1 ; les classes « …OnDemand… » attrapées par
  le filtre sont également vertes).
- `./gradlew :engine-core:test --tests "com.programmesport.regional.*"` : 38/42 verts ;
  **les 4 rouges existent à l'identique sur le commit de base `18c712fa0`** (vérifié en
  stashant mes changements) : `symlinkHostileArchiveAndWideHashStayHonest`,
  `realLegacyArchiveReopens…`, `openMapTilesArchiveImports…`,
  `streamingWriterMatchesExistingCodecAndRejectsSymlinkInput` — échecs d'environnement
  Windows local (privilège symlink manquant, fixtures), **aucun lien avec mes changements**,
  aucun test existant affaibli ni assertion retirée.

## Limites et remarques

- **60 000 tuiles vs 1,5 Go** : avec l'estimation demandée de 90 Ko/tuile, le plafond
  d'octets (≈ 16 276 tuiles) est toujours atteint avant celui des tuiles. Les deux limites
  sont implémentées comme demandé ; celle des tuiles est une ceinture de sécurité si
  l'estimation change.
- Le `delete(slug)` du téléchargeur est un retrait fichier minimal (le module a son propre
  répertoire, hors du stockage chiffré et des budgets `.omap`/régional existants) — aucun
  branchement UI fait, conformément à la mission.
- L'archive raster utilise la compression de tuiles « aucune » (PNG déjà compressés) :
  relecture plus simple côté carte, cohérent avec les lecteurs PMTiles raster. Claude
  branchera `demSourceFor` sur la source `raster-dem` (encoding terrarium) de
  `MapLibreRouteRenderer` — le format d'URL `pmtiles://<chemin absolu>` (trois slashes
  effectifs sur chemin Unix) est documenté dans `DemModuleSource.kt`.
- Assemblage : le staging des tuiles + l'archive en construction coexistent (≈ 2× la
  taille des données en pointe) avant publication atomique ; acceptable pour 1,5 Go max.

## Questions

1. La vue « couvre la vue » est interprétée comme **containement complet** de la vue dans
   l'emprise du module (couverture partielle → null, retour au réseau). Confirmer si une
   couverture partielle avec bascule locale/réseau est souhaitée un jour.
2. Budget disque : les modules de relief vivent dans leur propre répertoire, sans plafond
   global multi-modules (chaque module ≤ 1,5 Go, mais N modules possibles). Faut-il un
   plafond d'ensemble côté intégration Android ?
