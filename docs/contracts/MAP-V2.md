# Contrat MAP-V2 — moteur cartographique Outdoor V2 (laboratoire MapLibre)

> Statut : **contrat v1, écrit avant implémentation** (2026-10-07), contre le HEAD Work
> `b77170725bca1198281431e742ede1fe4397c86a`. Révisions datées en fin de document.
> Module : `:map-v2` (Kotlin/JVM pur), paquet `com.programmesport.map`.
> Adaptateur Android expérimental : `labs/maplibre-android/` (hors `settings.gradle.kts`).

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

Module pur : `:domain-model`, kotlinx-serialization. Adaptateur : MapLibre Native Android
(BSD-2-Clause), **non ajouté au build de l'application** dans ce lot ; décision et mesures dans
`MAPLIBRE-EVALUATION.md`.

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
