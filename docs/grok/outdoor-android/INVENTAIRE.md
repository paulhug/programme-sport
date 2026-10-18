# Inventaire Outdoor : produit Android et laboratoire (18/10/2026)

Base produit : `ec3874e8`, soit 22b3f3ab (tête de la PR #99 Codex), plus 53a675ec et le reçu de qualification de la PR #101.
Laboratoire `paulhug/programme-sport-lab` : `grok/g55-chaine-outdoor` @ 381f4a5 (code 75a1eb37). Elle contient G52 (7a6c6a5d), G53 (7983557), G54 (39244b1) et G55. `grok/outdoor-2027` @ efaf1fe est un ancêtre de travail : la PR #95 de Work l'a déjà largement consommé.

Légende : **P** dans le produit Android (chemin) · **L** seulement dans le laboratoire · **—** absent partout · **I** intégré par cette branche (commit).

| Domaine | État | Où |
|---|---|---|
| Planification et carte (MapLibre, styles, caméra) | P | `app-ui/.../OutdoorMap2027.kt`, `OutdoorMapHost.kt`, `NativeMap*.kt`, `MapLibreRouteRenderer.kt`, `map-v2/` |
| Recherche de lieux et placement (géocodeur IGN, geste de placement) | P | `app-ui/.../PlaceSearch2027.kt`, `RoutePlanner.kt`, `experience-2027/.../PlaceAdmission.kt` |
| Recherche avancée : homonymes, international, index local hors ligne | L | `osm-topology-lab/.../place/GeoNamesIndex.kt`, `PlaceIndexStore.kt`, `WorldPlaceSearch.kt`, `OsmAddressPack.kt`. Il faudrait des packs de données et une décision de licence et de distribution : non démarré côté produit |
| Itinéraires marche, rando, trail, course, vélo, VTT | P | `connectors/.../RouteService.kt`, `RouteController.kt`, `engine-core/.../BicycleRoutes.kt`, `RouteVariantSearch.kt`, `RouteNetworkRank.kt` |
| Boucles, allers-retours, étapes | P | `domain-model/.../Routes.kt`, `RouteSegments.kt`, `RouteWaypointsEditor.kt`, `RouteWaypointEdits.kt` |
| Comparaison de variantes et choix du chemin | P (IGN reçues, sentier d'abord) / L (`RouteComparison`) | `RouteVariantSearch.kt`, `RouteNetworkRank.kt` ; `RouteComparison` reste au laboratoire |
| Profil altimétrique, pentes | P | `engine-core/.../RouteProfile.kt`, `map-v2/.../RouteProfile.kt`, `RouteTerrainDetails.kt`, `experience-2027/.../OutdoorRelief.kt` ; `ElevationQuality` reste au laboratoire |
| Données manquantes, incertaines, périmées | P | `RouteFreshness.kt`, `OutdoorConfidence.kt`, `route-safety-v2/` |
| Hors ligne : itinéraires conservés, zones de carte, couverture, perte de réseau | P (Work #95) | `OfflineMapPanel.kt`, `OfflineZones2027.kt`, `OfflineRouteController.kt`, `OfflineMapFiles.kt`, `data-local/.../OfflineMapStore.kt`, `connectors/.../OfflineMapService.kt`, `engine-core/.../OfflineMapGeometry.kt` |
| Hors ligne : PMTiles, `OfflineCorridor`, `OfflinePreparation`, distinction géométrie et carte | L | `offline/PmTiles.kt`, `TilePackStore.kt`, `OfflinePreparation.kt`, `engine-core/OfflineCoverage.kt` (laboratoire) |
| GPX : import, export, points de passage | P | `engine-core/.../GpxImport.kt` (`AppModel.kt:1209`), `route-export-v2/`, `outing/RecordedGpx.kt` |
| GPX : heures reçues, `Salvage` | L | `track/GpxReceivedTimes.kt` et Salvage au laboratoire |
| Multisport : séances, transitions, pas de faux raccord | P (séances) / L (géométrie par discipline) | `engine-core/.../Multisport*.kt` ; `multisport/Itinerary`, `MultisportGpx` au laboratoire |
| Suivi de sortie : GPS volontaire, distance mesurée, temps écoulé et actif, pauses, trous, reprise après mort, arrivée, résumé, journal commun | P (G49, Work #95, GK-I-01/02) | `OutdoorRecordingService.kt`, `OutdoorRecordingRuntime.kt`, `OutdoorRecordingPanel.kt`, `engine-core/.../outing/*`, `data-local/.../EncryptedOutingPersistence.kt`, `OutdoorActivityLink.kt` |
| **G52 : mouvement mesuré du guidage** | **I** (4c2364c3) | `outdoor-follow/.../nav/GuidanceMotion.kt`, `LiveGuidance.kt` ; écran `OutdoorGuidancePanel.kt` (progression, ETA ou raison) |
| **G53 : annonces sans répétition (manœuvre, hors parcours, retour)** | **I** (b6391f64) | `outdoor-follow/.../nav/CourseCues.kt` ; `AndroidGuidanceOutput.kt` (TTS fr-FR, haptique de vue) |
| **G54 : roadbook (étapes, pauses déclarées, cumuls, horaires, lumière du jour)** | **I** (9c2d25af) | `outdoor-follow/.../outing/Roadbook.kt` ; écran roadbook dans `OutdoorGuidancePanel.kt` ; `OutdoorRoadbookStore.kt` (chiffré, effaçable) |
| **G55 : chaîne de suivi sans second journal, reprise `resume.json`** | **I** (b6391f64) | `outdoor-follow/.../outing/OutdoorFollow.kt`, `ResumeSnapshotStore` ; `OutdoorGuidanceRuntime.kt`, crochet dans `OutdoorRecordingRuntime.accept` |
| Synthèse vocale et vibration | **I** partiel | `AndroidGuidanceOutput.kt` : TTS Android sur les textes de `CourseCues` ; haptique `View.performHapticFeedback` quand l’écran est visible. Vibration écran éteint : exigerait `VIBRATE`, non ajoutée (décision du propriétaire). |
| Guidage existant `navigation-v2` (`RouteNavigator`, `Guidance`) | P (module non branché sur `app-ui`) | `navigation-v2/` ; non branché, laissé tel quel |

## Ce que cette branche intègre (dans l'ordre)
1. G52 à G55 dans un module pur `:outdoor-follow` (copie des types purs du laboratoire, sans Android). Le module dépend de `:engine-core` et `:map-v2`.
2. Adaptateur Android : `OutdoorRecordingRuntime.accept` transmet la même position à `OutdoorFollow.onFix`. Pas de second GPS, pas de second journal.
3. Interface fonctionnelle de guidage dans le panneau d'enregistrement : lancer et couper le guidage, manœuvre suivante, progression, alertes hors parcours et retour, roadbook. Annonces lues par TTS, retour haptique. Structure restylable par Claude.
4. Reprise : `resume.json` (instantanés sans coordonnées), purgé après 7 jours sans toucher aux activités.

Ne sont pas démarrés : recherche de lieux internationale ou hors ligne, PMTiles et packs de tuiles, Salvage et heures GPX, géométrie multisport. Ils exigent des données, licences ou décisions hors de ce lot.

Note : `OfflinePreparation`, `PmTiles`, `TilePackStore`, `PlaceIndexStore`, `GeoNamesIndex` sont copiés dans `:outdoor-follow` uniquement comme fermeture de compilation de `Roadbook` (qui appelle `OfflinePreparation.assess` pour dire « géométrie sur l’appareil » ou « carte non installée »). Aucun écran, aucun téléchargement, aucun pack ne les branche.
