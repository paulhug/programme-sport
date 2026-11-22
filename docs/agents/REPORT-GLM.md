# Rapport GLM — modules « Relief et 3D »

Branche du lot 1 : `glm/module-relief` (intégré par Claude le 20/11 — merci).
Branche du lot 2 : `glm/lot2`, créée depuis `origin/claude/sharp-knuth-ox64hf` @ `c9dafad5a`.
Mise à jour finale : 20 novembre 2026.

## Lot 2 — brancher le relief téléchargé dans l'application

### 1. Gestion du module dans l'app — `app-ui/.../DemModulesImpl.kt` (nouveau)

- **`connectors/.../osmdata/RegionBounds.kt`** (nouveau) : table id → bbox des 48 régions du
  catalogue `OsmRegionCatalog`, enveloppes approximatives documentées (marge ~0,2°, volontairement
  larges). **`OsmModules.kt` n'est pas modifié.** Test : `RegionBoundsTest` (table = catalogue
  exactement, boîtes valides, extrêmes connus contenus — Ajaccio/cap Corse, Oslo/Tromsø).
- **`demPlanFor(region)`** (pur) : pyramide **z0..12** ; si la région ne tient pas dans les limites
  du module (1,5 Go / 60 000 tuiles), repli au zoom le plus fin qui y entre (jusqu'à z8).
  Résultat sur le catalogue réel (calcul slippy indépendant) : presque toutes les régions à z12 ;
  Allemagne, Italie, Royaume-Uni, Pologne à **z11** ; Norvège et Suède à **z10** (≈ 0,9 Go et 0,4 Go).
  Aucune région sans plan. Tests : `DemModulesPlanTest` (toutes régions couvertes, limites
  respectées, corse z12 = 536 tuiles, mayotte z12, germany/italy z11, norway/sweden z10).
- **`DemModulesImpl`** : états `NotInstalled / Waiting / Downloading(fraction) / Ready(taille, maxZoom)
  / Failed`, fichiers **`filesDir/dem/<slug>.pmtiles`** (+ staging `filesDir/dem/staging/<slug>`,
  reprise tuile par tuile du lot 1), `installed()` relu depuis les archives auto-descriptives.
- **WorkManager** (`DemModuleWorker`) : Wi-Fi exigé par défaut (`UNMETERED`), batterie et stockage
  non faibles, backoff exponentiel, une requête à la fois. *Priorité basse* : WorkManager n'a pas de
  priorité explicite pour un travail non expédié ; traduite par ces contraintes, le séquencement
  une-tuile-à-la fois et la cession à la carte. `checkActive()` avant chaque tuile lit
  **`OsmModulesImpl.mapInUse`** → pause immédiate (`Waiting` + `Result.retry`), reprise sans rien
  retélécharger. Le mécanisme d'annulation avant chaque tuile est prouvé par
  `DemModuleDownloaderTest.cancellationBeforeEachTilePublishesNothingAndKeepsTheSpool` (lot 1) ;
  le câblage ouvrier suit le modèle d'`OsmModuleWorker`.
- **Fetch** : `MapTileHttp().response(url)` (transport existant, **canal TILE**, `terrainTile` déjà
  admis — aucun hôte ajouté), gabarit `MapNetworkPolicy.TERRAIN_TILES` complété par tuile.
- **Budget commun 15 Go** : `remainingBudgetBytes(osm)` = `OsmModules.BUDGET_BYTES − OSM − relief` ;
  refus net avant tout travail. Tests : `DemModulesImplTest.budgetRefusalIsVisibleBeforeAnyScheduling`
  (message « 15 Go », non retentable, zéro requête) et, côté écran, la barre commune
  (320 Mo OSM + 51 Mo relief affichés).
- `DemModulesImplTest.aPublishedModuleReadsReadyCoversItsViewAndCountsInTheSharedBudget` :
  module réel publié par le moteur → état Prêt (taille, zoom), couverture de vue entière
  (`covering`, `sourceUrl` en `pmtiles://…`), Paris/non-couverture → null, budget partagé exact,
  suppression honnête (état, couverture et octets retombent à zéro).
- Engine-core : seul ajout au lot 1, un crochet `onProgress(reçues, total)` sur
  `DemModuleDownloader.download` (paramètre par défaut ; les tests du lot 1 restent verts).

### 2. Écran — `DownloadedMaps2027.kt`

Sous chaque région, `ReliefRow` : « Relief et 3D · environ X Mo » (estimation du plan, bouton
Télécharger désactivé sans budget) ; en cours : pourcentage + barre + Pause ; prêt :
« Relief prêt · X Mo · zooms 0 à N » + Supprimer ; échec : cause + Réessayer si retentable.
La barre d'en-tête compte désormais **données détaillées + relief** sur le budget commun.
Branché en production dans `NativeMap` (`DownloadedMaps2027(osm, dem)`).
**Les deux cas existants de `DownloadedMaps2027Test` restent verts, inchangés** ; deux cas
ajoutés : ligne Relief sous la région (téléchargement puis suppression) et barre de budget commune.

### 3. Carte — `MapLibreRouteRenderer.kt` / `NativeMap.kt` / `RoutePlanner.kt`

- `NativeRouteMap` calcule, pour l'enveloppe visible (`coverageEnvelope`), le module couvrant via
  `DemModulesImpl.covering()` — construit sur la fonction pure **`demSourceFor`** du moteur — et
  fabrique l'URL par `RegionalMapStyle.fileUrl` : **`pmtiles://file://<chemin>`**, schéma que
  MapLibre Android lit depuis 11.7.0 (projet en 13.6.1, cf. `RegionalMapStyle.kt`). Aucune URL
  réseau n'est émise pour ce relief.
- `routeMapStyle` crée la source `terrain-dem` (raster-dem, terrarium, 256) : **module local
  prioritaire** (maxzoom = zoom du module, ≤ 12) dès qu'il couvre la vue, **sinon le serveur
  Terrarium admis** (maxzoom 14, comportement inchangé) ; hors ligne (zone IGN téléchargée ou carte
  régionale) sans module couvrant : **aucune** source de relief plutôt qu'une requête cachée.
  Toujours rien à plat (terrain3D seul quand la caméra est inclinée).
- **Pas de rechargement au déplacement** : l'URL du relief est une clé du calcul de style
  (`computed(...)`), elle ne change que quand la couverture bascule ; glisser dans la zone couverte
  ne réinstalle pas le style.
- Branché en production : `RoutePlanner` passe `vm.demModules` (`AppModel.demModules`).
- Tests : `RouteMapStyleTerrainDemTest` (4) — URL locale exacte/maxzoom/terrarium et aucune trace
  réseau dans la source locale ; serveur admis sinon ; hors ligne sans module = rien, avec module =
  relief local ; rien à plat.

### Commits (glm/lot2)

1. `4b9da0ad5` Relief par région : boîtes du catalogue, planificateur, module applicatif WorkManager avec budget commun
2. `908ba56f6` Écran Cartes téléchargées : ligne Relief et 3D par région, budget commun affiché
3. `4a6b14344` Carte : le relief local couvre la vue via pmtiles, sinon le serveur admis, sans rechargement au glissement

## VÉRIFICATION FINALE — 20/11/2026

Chaque exigence relue et prouvée :

| Exigence | Preuve |
|---|---|
| Région du catalogue + bbox sans modifier OsmModules.kt | `RegionBoundsTest` (2) ; diff sans OsmModules.kt |
| Plan maxZoom 12 (repli documenté pour vastes régions) | `DemModulesPlanTest` (2) |
| WorkManager Wi-Fi/basse priorité, pause quand la carte est utilisée | code `DemModuleWorker` (contraintes, `mapInUse` lu avant chaque tuile) ; mécanisme d'annulation prouvé par `DemModuleDownloaderTest` |
| Fetch par MapTileHttp canal TILE, aucun hôte nouveau | code ouvrier ; `NetworkPolicyHostsAuditTest`/`MapOverlayPolicyTest` verts |
| filesDir/dem/<slug>.pmtiles | `DemModulesImplTest.aPublishedModule…` |
| États (fraction, taille, échec) + budget commun | `DemModulesImplTest` (2), `DownloadedMaps2027Test` (4) |
| Écran : deuxième ligne + Télécharger/Pause/Supprimer + progression, test existant intact | `DownloadedMaps2027Test` : 2 cas anciens verts inchangés + 2 nouveaux |
| Carte : source locale pmtiles://… sinon en ligne, sans rechargement au déplacement | `RouteMapStyleTerrainDemTest` (4) ; clé de style = URL de couverture |
| Compilation | `:app-ui:compileDebugKotlin` BUILD SUCCESSFUL ; modules engine-core/connectors compilés via leurs tests |
| Tests | engine-core `regional.*` : 38/42 (les 4 rouges **préexistants, re-prouvés identiques sur `c9dafad5a` base** : privilège symlink Windows + fixtures — aucune altitude de mes changements) ; **connectors complet vert** ; app-ui ciblé : Dem/DownloadedMaps/RouteMapStyle **12/12 verts** ; lot 1 Dem engine-core 10/10 verts |
| Gate | `python3 tools/v2/quality/gate.py --strict` → « 0 erreur, 0 avertissement », **exit 0** |
| Fichiers interdits | `git diff --name-only c9dafad5..glm/lot2` : 13 fichiers, tous dans engine-core/connectors/app-ui (mes modules + branchemments demandés) ; **rien sous tools/v2, docs/evidence, stockage chiffré, schémas, permissions, signature** |

Limites honnêtes :
- les 4 tests régionaux rouges sont un fait d'environnement Windows local (symlink), re-vérifiés
  sur le commit de base sans mes changements ;
- la pause « carte utilisée » suit le modèle `OsmModuleWorker` (pas de test WorkManager dédié :
  WorkManager n'est pas initialisé en test unitaire — documenté ci-dessus) ;
- « priorité basse » WorkManager : contraintes + séquencement + cession à la carte (pas d'API de
  priorité non expédiée) ;
- zoom < 12 pour les vastes régions (jamais < z10 sur le catalogue), estimations toutes ≤ 1,35 Go.

**PRÊT À INTÉGRER**

## TOUS LES LOTS TERMINÉS

(Lot 1 `glm/module-relief` intégré par Claude le 20/11 ; lot 2 `glm/lot2` : rapport ci-dessus.)
