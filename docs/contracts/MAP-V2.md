# Contrat MAP-V2 — moteur cartographique Outdoor V2 (laboratoire MapLibre)

> Statut : **implémenté, testé localement (banc JVM) ; style validé par l'outil officiel et rendu
> par MapLibre GL JS en laboratoire** — contrat v1 écrit contre `b771707`, révisé (§14) contre
> `b8f60a3`, où Work a intégré MapLibre Native. Rien n'a été exécuté sur Android ni sur Galaxy.
> Module : `:map-v2` (Kotlin/JVM pur), paquet `com.programmesport.map`.
> Laboratoire : `tools/v2/maplibre-lab/` ; évaluation : [MAPLIBRE-EVALUATION.md](MAPLIBRE-EVALUATION.md).

## 1. Rôle et frontières

Séparer **ce que la carte montre** (données, style, caméra, interactions) de **qui la dessine**
(Canvas Compose actuel, MapLibre Native, autre). Le module pur fournit :

- un contrat de moteur (`OutdoorMapEngine`) que tout moteur de rendu implémente ;
- un style Programme Sport clair/sombre au format **MapLibre Style Spec v8** (JSON), construit
  depuis les sources réellement autorisées par `MapNetworkPolicy` (IGN Géoplateforme, OSM) et
  depuis les paquets hors ligne WFS existants (`OfflineMapFeature`) ;
- les données de couches : itinéraire par tronçon avec halo, étapes, POI hiérarchisés, curseur ;
- le profil altimétrique et sa synchronisation bidirectionnelle avec la carte ;
- le cadrage caméra (Web Mercator) et des animations qui respectent la réduction des animations ;
- la simplification **de rendu** des grandes géométries, sans toucher aux observations ;
- un modèle d'accessibilité textuel de l'itinéraire.

Il ne fait pas : calcul d'itinéraire (reste `RouteService`/`RouteMath` de Work), réseau,
téléchargement hors ligne, écran Outdoor. **Aucun segment n'est fabriqué** : un tronçon absent
ou en échec n'est pas dessiné et n'est pas relié par une droite.

## 2. Types exposés (Kotlin)

| Type | Rôle |
| --- | --- |
| `OutdoorMapEngine` | contrat de rendu : style, données, caméra, écouteur d'événements, cycle de vie |
| `MapEvent` | `MapTapped`, `RouteTapped(position)`, `WaypointTapped`, `WaypointDragged`, `CameraIdle`, `StyleFailed` |
| `MapStyleDocument`, `ProgrammeSportMapStyle`, `MapPalette`, `MapThemeMode` | style v8 sérialisé, palettes claire/sombre proposées |
| `BaseMapSource` | `IgnPlanRaster`, `IgnOrthoRaster`, `IgnReliefRaster`, `OsmRaster`, `OfflinePackage` — URL, attribution, zooms, conditions |
| `RouteLayerData`, `RouteGeoJson` | FeatureCollection par tronçon (statut, index, distance) — jamais de jonction inventée |
| `WaypointMarker`, `WaypointRole` | départ, arrivée, étape ordonnée, point de boucle |
| `PoiHierarchy`, `PoiRank` | rang par couche/nature, budget de libellés par zoom, libellés génériques exclus |
| `RouteProfile`, `ProfileSample`, `ProfileStats` | distance cumulée, altitude par tronçon (absente si inconnue), D+/D- (hystérésis 3 m comme `RouteMath.ascent`) |
| `RouteIndex`, `RoutePosition` | carte → profil (projection du toucher), profil → carte (interpolation le long du tronçon) |
| `CameraCommand`, `CameraPlanner`, `CameraAnimation`, `Viewport` | cadrage, survol d'étape, durées 0 ms en réduction d'animations |
| `RenderSimplifier` | Douglas–Peucker par zoom ; extrémités, étapes et extrêmes d'altitude conservés |
| `RouteAccessibility` | résumé et liste d'étapes lisibles par lecteur d'écran |
| `OfflineLayerGeoJson` | paquets WFS hors ligne → sources GeoJSON locales du style |
| `TileBudget` | estimation de tuiles par zone (justifie l'absence de pré-chargement de tuiles interactives) |

## 3. Entrées / sorties

Entrées : `RunningRoute` (géométrie par tronçon, `elevationSegments`, `waypoints`, `shape`),
`OfflineMapManifest`/`OfflineMapFeature`, mode clair/sombre, réduction des animations, taille de
la vue en pixels. Sorties : JSON de style, GeoJSON, commandes caméra, profils, positions,
descriptions textuelles.

## 4. Erreurs

- Route invalide (selon les mêmes bornes que `RouteMath.valid`) : refus explicite, aucune couche.
- Tronçon sans altitude : profil marqué « relief indisponible » sur ce tronçon, aucune
  interpolation entre tronçons ni valeur à zéro.
- Toucher loin de l'itinéraire (au-delà de la tolérance en mètres) : `null`.
- Style refusé par le moteur : `MapEvent.StyleFailed` avec la raison ; le moteur de Work garde
  son rendu actuel (repli).

## 5. Cycle de vie, threading

- Module pur : fonctions sans état, thread-safe ; préparation des données (GeoJSON, profil,
  index) **hors fil principal**.
- Adaptateur MapLibre : toute méthode de `OutdoorMapEngine` est appelée sur le fil principal
  (exigence MapLibre) ; cycle `onStart/onResume/onPause/onStop/onLowMemory/onDestroy` relayé
  depuis le cycle de vie Compose ; `onSaveInstanceState` pour la caméra.

## 6. Performance

Mesuré en JVM dans ce lot (préparation des données sur le trek public réel de Work) ; le rendu
GPU, la fluidité et la mémoire sur Galaxy **ne sont pas mesurables ici** et restent à mesurer
sur appareil avant adoption (voir `docs/contracts/MAPLIBRE-EVALUATION.md`).

## 7. Persistance

Aucune. La caméra peut être sauvegardée par l'écran (`CameraState`, sérialisable).

## 8. Confidentialité, réseau, licences

- Aucune donnée personnelle n'est envoyée : le style ne référence que des URL de tuiles publiques
  déjà autorisées par `MapNetworkPolicy`, sans paramètre lié à l'utilisateur.
- La position de l'utilisateur n'est **pas** utilisée ; l'adaptateur MapLibre doit retirer les
  permissions de localisation et Wi-Fi que la bibliothèque déclare (fusion de manifeste).
- Hors ligne : uniquement les paquets WFS sous Licence Ouverte 2.0 déjà produits par
  `OfflineMapService`. **Jamais** de pré-chargement massif de tuiles depuis un serveur interactif
  (IGN WMTS, `tile.openstreetmap.org`), donc pas d'`OfflineManager` MapLibre sur ces sources.
- Attributions affichées : « © IGN · Géoplateforme », « © OpenStreetMap contributors »,
  « IGN · Licence Ouverte 2.0 » hors ligne.

## 9. Accessibilité

La carte n'est jamais le seul accès : `RouteAccessibility` décrit distance, D+, tronçons et
étapes ; contrôles ≥ 48 dp ; la difficulté et l'état d'un tronçon ne sont pas portés par la seule
couleur (motif de trait + libellé) ; animations caméra supprimées en réduction d'animations.

## 10. Dépendances

Module pur : `:domain-model`, kotlinx-serialization (tests : `:engine-core` pour comparer à
`RouteMath`). MapLibre Native Android (BSD-2-Clause) est la dépendance de **Work** depuis `b8f60a3`
(`org.maplibre.gl:android-sdk:13.6.1`) ; le laboratoire utilise, hors application,
`@maplibre/maplibre-gl-style-spec` 26.4.4 (ISC) et `maplibre-gl` 6.13.0 (BSD-3-Clause).

## 11. Points d'extension

Sources vectorielles (tuiles Plan IGN vectorielles) si leurs conditions et URL sont confirmées ;
relief `raster-dem` si une source sous licence compatible est retenue ; caméra 3D ; mode suivi.

## 12. Hypothèses

`RunningRoute.segments` et `elevationSegments` gardent leur sémantique actuelle (tronçons
validés séparément, altitude jamais interpolée entre tronçons). `OfflineMapLayer` garde ses
douze couches.

## 13. Révisions

| Date | HEAD Work | Changement |
| --- | --- | --- |
| 2026-10-07 | `b771707` | contrat initial |
| 2026-10-07 | `b8f60a3` | Work a intégré MapLibre Native (`MapLibreRouteRenderer`) : pas d'adaptateur Android concurrent ; `:map-v2` fournit la logique pure et un style compatible avec ses identifiants ; ajout de `locateAll` (passages répétés) |
| 2026-10-07 | `eb058ea` | manifeste : permissions de localisation et Wi-Fi retirées, Vulkan facultatif (conditions 1–2 de l'évaluation) ; `MapLibreRouteRenderer.kt`, `NativeMap.kt`, `Routes.kt`, `RouteMath.kt` inchangés ; module recompilé et testé contre ce HEAD : vert |
| 2026-10-08 | `b33b910` | **réponse à la revue Work** (`docs/REVUE-INTEGRATION-CLAUDE-V2.md`) : grille de `RouteIndex` **bornée** (cellules traversées par l'arête, et non plus sa boîte englobante ; arête > 2 048 cellules ≈ 300 km tenue à part et vérifiée à chaque recherche), largeur des cellules et portée de recherche **corrigées par cos(latitude)**, **antiméridien** traité dans l'interpolation, la projection, la simplification de rendu et le cadrage (`GeoWrap`). 4 tests ajoutés (`RouteIndexRobustnessTest`) : saut de 1 500 km indexé en < 10 cellules, toucher à 240 m retrouvé à 45°, 69,6° et 78,2° N sans faux positif à 270 m, tracé de Taveuni (Fidji) traversant 180° : 4,3 km et non 38 000, cadrage zoom > 10. Mêmes octets qu'avant hors antiméridien (aller-retour exact conservé) |

## 14. Ce qui est livré (révision 1)

| Élément | Fichier | Rôle |
| --- | --- | --- |
| Index carte ↔ profil | `RouteIndex.kt` | tronçons, distances (haversine de `RouteMath`), `pointAt`, `locate(at, tolérance, near)`, `locateAll` |
| Profil | `RouteProfile.kt` | échantillons par tronçon, `elevationAt`, D+/D- (hystérésis 3 m), total refusé si relief partiel |
| Caméra | `MapCamera.kt` | `CameraPlanner.fit` (Web Mercator, marges, tuile 512/256), `CameraAnimation.forMotion`, `CameraCommand` |
| Données de couches | `MapLayersData.kt` | `RenderSimplifier`, `RouteGeoJson` (tronçons indexés, étapes typées), `PoiHierarchy`, `RouteAccessibility` |
| Style | `MapStyleV2.kt` | `BaseRasterLayer` (miroir exact de `MapLayer`), `MapPalette` clair/sombre, `MapStyleV2.build`, `StyleLint` |
| Contrat de moteur | `OutdoorMapEngine.kt` | interface, `MapEvent`, `MapTapRouter` |

### Correspondance avec le rendu de Work (`MapLibreRouteRenderer.kt`, b8f60a3)

| Work | `:map-v2` | Intérêt |
| --- | --- | --- |
| `routeMapStyle(...)` | `MapStyleV2.build(Options)` | mêmes identifiants de sources et couches ; + thème sombre, étapes typées, curseur, `symbol-sort-key` |
| `mapRouteJson`, `mapPointsJson` | `RouteGeoJson.legs/waypoints/point` | propriétés `leg`, `role`, `order` ; simplification de rendu optionnelle |
| `mapLabels` (16 premiers noms distincts) | `PoiHierarchy.labels` | rang et budget par zoom, intitulés génériques exclus |
| `ElevationChart` (plus proche échantillon < 25 m, 180 points) | `RouteIndex` + `RouteProfile` | géométrie complète, passages répétés, interpolation intra-tronçon |
| clic → `onInspect(point)` | `MapTapRouter.route(at, index, zoom, cursorM)` | tolérance 48 dp en mètres, événement typé |
| `easeCamera(update, 280)` / `moveCamera` | `CameraPlanner` + `CameraAnimation` | cadrage avec marges ; même règle de mouvement réduit |

### Branchement proposé (non compilé ici)

```kotlin
// Hors fil principal :
val index = RouteIndex(route); val profile = RouteProfile(index)
val style = MapStyleV2.build(MapStyleV2.Options(if (dark) MapThemeMode.DARK else MapThemeMode.LIGHT, layers.map { BaseRasterLayer.valueOf(it.name) }, local, coverage))
// Fil principal (MapLibre) :
map.setStyle(Style.Builder().fromJson(style.toString()))
style.getSourceAs<GeoJsonSource>("route")?.setGeoJson(RouteGeoJson.legs(route, RenderSimplifier.toleranceFor(zoom, lat)))
style.getSourceAs<GeoJsonSource>("profile-cursor")?.setGeoJson(RouteGeoJson.point(index.pointAt(cursorM)?.point))
map.addOnMapClickListener { at -> when (val e = MapTapRouter.route(GeoPoint(at.latitude, at.longitude), index, map.cameraPosition.zoom, cursorM)) {
    is MapEvent.RouteTapped -> cursorM = e.position.distanceM   // le profil suit
    is MapEvent.MapTapped -> onPick(e.at)
    else -> Unit }; true }
```

### Tests (11, verts sur le banc local) et mesures

Trek public réel : 5 tronçons, distance égale à `RouteMath` à 1e-6 m près et à IGN à 1 % près ;
aller-retour profil → carte → profil < 1 m sur 401 positions ; passages répétés de Ceillac rendus
tous les deux et départagés par le curseur ; tolérance stricte ; relief absent sans total ni
altitude ; relief construit (synthétique, étiqueté) : hystérésis identique à `RouteMath.ascent`,
aucune interpolation entre tronçons ; cadrage contenant tout le trek au-dessus d'une feuille ;
simplification fidèle à la tolérance (−60 % de points minimum) ; GeoJSON par tronçon ; hiérarchie
des lieux ; style V2 conforme, identifiants de Work présents, URL WMTS identiques à `RouteMath.query` ;
chaque défaut de style connu nommé. Mesures : voir [MAPLIBRE-EVALUATION.md](MAPLIBRE-EVALUATION.md).

### Limites connues

- Pas de relief `raster-dem` ni de courbes vectorielles : seulement les rasters IGN existants.
- Le thème sombre calme les tuiles raster (luminosité, saturation) mais ne les « inverse » pas :
  un fond IGN reste clair de nature ; le rendu sombre est surtout pleinement maîtrisé hors ligne.
- Les mesures de rendu viennent d'un Chromium logiciel : aucune valeur de fluidité ou de mémoire
  n'est revendiquée pour un téléphone.
