PRÉPARATION WORK — NON NORMATIVE

# Inventaire Outdoor généré

32 capacités ; 167 fichiers empreintés. Revue courante : True ; preuves locales courantes : True.
Aucune capacité Outdoor globale déclarée production-ready. JNI/GPU/appareil physique non exécutés. Les conclusions sont une revue de code datée, jamais un contrat Experience.

| ID / capacité | Maturité revue | Couche | Preuve exécutée dans ce lot | Galaxy |
|---|---|---|---|---|
| maplibre — Renderer Android actuel | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Android natif / JNI / GPU | MapLibreStyleTest:5, MapNativeLifetimeTest:4 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| canvas-fallback — Fallback actuel | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Compose / Canvas | OutdoorMapLocationTest:8 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| native-gestures — Pan, pinch, tap et interception | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Android dispatch / Compose parent | NativeMapGestureHostTest:1, OutdoorPlatformBoundaryTest:2 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| waypoint-drag — Drag et commandes d'étapes | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Compose | RouteWaypointEditsTest:3, RouteWaypointsDragTest:3 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| selection-poi — Sélection de trace et POI | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Compose / Android adapter | MapLibreStyleTest:5, RouteProfileInspectionTest:3 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| search-geocoding — Recherche et géocodage | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Connecteur / logique pure | Non rejoué (STALE_OR_NOT_EXECUTED_THIS_LOT) | Sans preuve physique |
| nearby-venues — Terrains proches | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Connecteur / Compose | Non rejoué (STALE_OR_NOT_EXECUTED_THIS_LOT) | Sans preuve physique |
| location-consent — Localisation, permissions et qualité | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Android LocationManager | OutdoorProgressTest:22, OutdoorLocationControllerTest:34, OutdoorLocationUiTest:24 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| location-lifecycle — Owner GPS et callbacks tardifs | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Android / Compose lifecycle | OutdoorLocationControllerTest:34, OutdoorLocationUiTest:24 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| live-network-privacy — Frontière GPS → réseau | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Android adapter / Compose | MapLibreTransportTest:2, MapNativeLifetimeTest:4, OutdoorMapLocationTest:8 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| native-owner — Lifecycle MapView | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Android LifecycleRegistry / adapter | MapNativeLifetimeTest:4, OutdoorPlatformBoundaryTest:2 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| savedstate — SavedState et récupération froide | SIMULÉ / ROBOLECTRIC UNIQUEMENT | Compose / repository | OutdoorMapLocationTest:8, RouteItineraryJourneyTest:1 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| routing — Calcul de routes et formes | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / connecteurs | RouteControllerTest:1 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| edit-invalidates — Édition et géométrie périmée | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / Compose | RouteControllerTest:1, RouteWaypointEditsTest:3, RouteItineraryJourneyTest:1 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| offline-format — Paquet offline et compatibilité | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Données / stockage JVM | OfflineMapStoreTest:11 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| offline-download — Estimation, pagination, progression et retry | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Connecteur / coroutine Android | OfflineMapServiceTest:4 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| offline-storage — Publication, remplacement, suppression et limites | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Fichiers privés / AES-GCM / Android Keystore | OfflineMapStoreTest:11 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| offline-viewport — Couverture, viewport borné et fallback | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / fichiers / Compose | OfflineMapStoreTest:11 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| offline-resume — Reprise durable de téléchargement | ABSENT | Plateforme manquante | OfflineMapServiceTest:4 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| profile — Altitude, pente et inspection | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / Compose | OutdoorCapacityBoundaryTest:3, RouteTerrainTest:4, RouteProfileInspectionTest:3 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| terrain — Terrain, attributs et inconnus | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / connecteurs | RouteTerrainTest:4 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| current-progress — Progression actuellement raccordée | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / Android adapter | OutdoorCapacityBoundaryTest:3, OutdoorProgressTest:22, OutdoorLocationUiTest:24 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| map-v2-candidate — Index carte/profil et moteur candidats | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure non raccordée Android | MapEngineTest:11, RouteIndexRobustnessTest:4 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| navigation-v2-candidate — Navigation stateful candidate | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure / positions simulées | NavigationEngineTest:24 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |
| safety-v2-candidate — Confidence/praticabilité candidate | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure | SegmentConfidenceTest:8 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| feedback-persistence — Signalements : interface et mémoire | INCOMPLET | Interface pure / mémoire volatile | SegmentConfidenceTest:8 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| gpx-current — GPX import/export Android actuel | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Parser pur / Android SAF | OutdoorCapacityBoundaryTest:3 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| export-v2-candidate — Formats et handoff candidats | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Logique pure | RouteExportTest:12 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| public-routes — Catalogue de parcours publics | ABSENT | Capacité manquante | RouteItineraryJourneyTest:1 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| network-cache — Transport, cache et provenance | IMPLÉMENTÉ MAIS PREUVE LIMITÉE | Connecteurs / Android decode | MapLibreStyleTest:5, MapLibreTransportTest:2 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| legacy-claims — Anciennes conclusions superseded | SUPERSEDED | Documentation historique | OutdoorLocationControllerTest:34 (CURRENT_TARGETED_LOCAL_EXECUTION) | Sans preuve physique |
| performance-bounds — Budgets prouvés et coûts restant ouverts | INCOMPLET | Logique pure / serialization Android | OfflineMapStoreTest:11, OutdoorCapacityBoundaryTest:3, MapLibreStyleTest:5, OutdoorPlatformBoundaryTest:2 (CURRENT_TARGETED_LOCAL_EXECUTION) | Ouvert |

## maplibre — Renderer Android actuel

MapView réel, style inline, HTTP gardé, TextureView ; SDK 13.6.1 dans app-ui. Rotation/tilt désactivés. Le style map-v2 n'est pas le style Android courant.

Initialisation refusée sous Robolectric. Aucun test de ce lot n'exécute MapLibre JNI/GPU ; Vulkan et poids des quatre ABI restent physiques.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:145`, `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt:166`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## canvas-fallback — Fallback actuel

Canvas/tuiles locales consultables lorsque le natif n'est pas disponible ; chemin effectivement utilisé au banc Robolectric.

Ne pas le supprimer avant preuve native Galaxy. Sa fluidité ne prouve pas MapLibre.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt:290`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:62`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## native-gestures — Pan, pinch, tap et interception

DOWN renouvelle disallow-intercept avant dispatch ; event original transmis. POINTER_DOWN/CANCEL interdisent le tap ; UP/CANCEL libèrent le parent après l'enfant. Zoom/pan SDK activés ; clic route/carte raccordé.

Enfant Android factice, pas moteur de gestes MapLibre. Long press carte et drag natif d'étape non raccordés. P46-01/P46-02 restent ouverts ; pas de seuil physique changé.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMapGestureHost.kt:11`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:172`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## waypoint-drag — Drag et commandes d'étapes

Long press de la poignée Compose, centers réels figés au début du drag ; annulation sans mutation, reorder par IDs. Monter/Descendre/Modifier/Retirer disponibles. Cache pruné aux IDs courants.

Drag de carte géographique absent ; P46-03 physique ouvert. Grand texte/TalkBack parlé/portée du pouce restent Galaxy.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/RouteWaypointsEditor.kt:16`, `engine-core/src/main/kotlin/com/programmesport/RouteWaypointEdits.kt:37`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## selection-poi — Sélection de trace et POI

Tap sélectionne un point existant de trace/profil ou un POI du paquet WFS. Labels locaux : étapes et au plus 16 noms POI distincts, aucun téléchargement de police.

Tolérances/hiérarchie Claude map-v2 restent candidates ; inspection linéaire des points. Pas de catalogue public de parcours en ligne.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt:211`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:288`
Contrats : docs/contracts/MAP-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## search-geocoding — Recherche et géocodage

IGN completion/search ; coordonnées manuelles ou départ explicite peuvent orienter la requête. Aucun branchement direct depuis le GPS live.

API distante, dépend de réseau/source ; recherche n'est pas routage offline. Réponses publiques archivées ne prouvent pas le service aujourd'hui.

Sources : `connectors/src/main/kotlin/com/programmesport/RouteService.kt:158`, `engine-core/src/main/kotlin/com/programmesport/RouteGeography.kt:6`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : None ; STALE_OR_NOT_EXECUTED_THIS_LOT ; CURRENT_SOURCE_REVIEW.

## nearby-venues — Terrains proches

Recherche IGN de terrains/lieux pour les modes métier depuis le départ demandé ; choix volontaire, accès calculé distinct des répétitions sur place.

Pas de garantie d'ouverture ou d'accès réel ; GPS live non injecté comme départ implicite.

Sources : `connectors/src/main/kotlin/com/programmesport/RouteService.kt:180`, `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:115`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : None ; STALE_OR_NOT_EXECUTED_THIS_LOT ; CURRENT_SOURCE_REVIEW.

## location-consent — Localisation, permissions et qualité

Fine/coarse ensemble seulement à l'activation ; refus, approximatif, précis, révocation, providers disabled/unavailable, délai initial, qualité inconnue/faible/périmée représentés. Fraîcheur monotone et précision rapportée, jamais inventée.

Providers/OEM/radio/permissions réelles nécessitent Galaxy. Le provider Android NETWORK n'est pas un consentement produit pour transmettre la position aux API cartographiques.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationController.kt:88`, `domain-model/src/main/kotlin/com/programmesport/OutdoorLocation.kt:4`
Contrats : docs/OUTDOOR-LOCALISATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## location-lifecycle — Owner GPS et callbacks tardifs

Uniquement foreground RESUMED ; pause/stop/disposal retirent listeners/receiver/tick et fix. Génération refuse callbacks tardifs. Nouvel owner démarre inactif ; opt-in non SavedState, pas de service GPS ni trace persistée.

Recomposition/disposal et nouveau controller prouvés localement ; mortalité OS réelle et nouvelles Activity physiques restent Galaxy.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt:67`, `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationController.kt:242`
Contrats : docs/OUTDOOR-LOCALISATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## live-network-privacy — Frontière GPS → réseau

Activation GPS suspend fonds distants ; la caméra garde sa qualification privée après stop. Consentement distinct pour tuiles autour de la position et ouverture externe ; sources live inline, ni URL GPS ni journal natif.

Tuiles autorisées révèlent la zone affichée. Caméra live/consentement/fix non Bundle. Vérification réseau native/OEM reste physique.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:419`, `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt:169`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:59`
Contrats : docs/OUTDOOR-LOCALISATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## native-owner — Lifecycle MapView

Start/resume/pause/stop/destroy/lowMemory explicites ; owner idempotent, callbacks tardifs gardés, références de calls libérées. Annulation HTTP d'un ancien job ne retire pas son remplaçant.

100 owners simulés ne prouvent ni fuite native View/Context, ni allocations GPU, ni batterie. Aucun ancien objet natif ne doit être réutilisé après destroy.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMapLifecycle.kt:29`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:214`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## savedstate — SavedState et récupération froide

Draft manuel : coordonnées, modes, étapes/IDs, undo, sélection de contrôles et offset journal en Bundle ; zoom/layers/toggles conservés. Routes confirmées séparément dans journal, paquets dans noBackupFilesDir. Géométrie proposée/controller non Bundle.

SavedState n'est pas un brouillon durable sans Bundle. GPS/following/position/caméra/consentement live exclus. Mort OS/SQLCipher/Keystore natifs distincts de restauration Robolectric.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:108`, `app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt:172`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## routing — Calcul de routes et formes

Cinq formes et RUN/WALK/BIKE, étapes stables jusqu'à 16, jambes calculées séparément, calcul/retry/cancel et résultats partiels distincts ; aucune ligne droite inventée pour combler une erreur.

Les packs WFS ne sont pas un graphe de routage. Le calcul nouveau reste distant ; caches de requêtes ne garantissent pas un trajet disponible hors réseau.

Sources : `domain-model/src/main/kotlin/com/programmesport/Routes.kt:33`, `connectors/src/main/kotlin/com/programmesport/RouteService.kt:193`, `engine-core/src/main/kotlin/com/programmesport/RouteSegments.kt:12`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## edit-invalidates — Édition et géométrie périmée

Insert/replace/remove/move/reverse invalident résultats/controller ; generation refuse ancienne réponse. Undo memento refuse un état qui n'est plus son after. Sélection et ID des routes confirmées restent réouvrables.

Process recreation ne restaure pas une ancienne géométrie comme nouveau calcul. P46-03 reste une preuve physique de manipulation.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:160`, `connectors/src/main/kotlin/com/programmesport/RouteController.kt:48`, `engine-core/src/main/kotlin/com/programmesport/RouteWaypointEdits.kt:7`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## offline-format — Paquet offline et compatibilité

Manifest v1, route/bounds/marge/provenance/license, pages WFS chiffrées, SHA-256 du ciphertext et AAD route/filename ; noms internes aléatoires. Métadonnées/couverture contrôlées sans overflow.

Pas MBTiles, pas cache raster déclaré package, pas style/font/glyph téléchargé. Schéma/version autre rejetés ; pas de migration offline v2 ni style-version persistée.

Sources : `domain-model/src/main/kotlin/com/programmesport/OfflineMaps.kt:49`, `data-local/src/main/kotlin/com/programmesport/OfflineMapStore.kt:77`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## offline-download — Estimation, pagination, progression et retry

Douze couches WFS réestimées (TTL 1h), pagination ordonnée, source/count/IDs contrôlés ; limites transfert/page/package. UI reçoit progression textuelle, cancel, retry par réestimation ; manifest seulement complet.

Pas de pourcentage octets garanti ni reprise persistante de transfert, pas de service download. Annulation avant commit laisse ancien paquet ; publication atomique commencée est NonCancellable.

Sources : `connectors/src/main/kotlin/com/programmesport/OfflineMapService.kt:37`, `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineRouteController.kt:53`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## offline-storage — Publication, remplacement, suppression et limites

Pages et manifest fsync/rename atomique, manifest dernier ; AAD+hash+GCM, racines nofollow. Remplacement conserve ancien jusqu'au commit ; suppression explicite, purge/reset key, plusieurs route-ID zones, budget total inclut ancien et temporaire.

Tests Java AES/GCM ≠ Keystore matériel ou crash au milieu de fsync. Corruption page détectée à lecture viewport ; une mauvaise manifest peut faire échouer summaries globales. Orphelins nettoyés au prochain download/discard, pas reprise de transfert.

Sources : `data-local/src/main/kotlin/com/programmesport/OfflineMapStore.kt:116`, `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineMapFiles.kt:12`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## offline-viewport — Couverture, viewport borné et fallback

Lecture par pages, clipping, limites features/points explicites et état limited/insideCoverage ; IO + debounce et generation. Géométrie route modifiée rend le paquet outdated ; consultation du package ne dépend d'aucun HTTP.

Bounds rectangulaire lat±85, pas zone antiméridien ; package incomplet jamais prêt. Hors couverture reste explicite ; un extrait vectoriel n'est ni topo imprimé, ni navigation, ni practicabilité.

Sources : `data-local/src/main/kotlin/com/programmesport/OfflineMapStore.kt:134`, `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineRouteController.kt:70`, `engine-core/src/main/kotlin/com/programmesport/OfflineMapGeometry.kt:64`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## offline-resume — Reprise durable de téléchargement

Jobs/estimates en mémoire ; cancel/retry repartent de l'extraction, aucun checkpoint persistant de pages ou ordonnanceur de reprise.

Claude décide s'il en a besoin ; aucune nouvelle UX/WorkManager/notification créée.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineRouteController.kt:20`
Contrats : docs/PLATFORM-2027-PERSISTENCE-MATRIX.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## profile — Altitude, pente et inspection

Source altitude GPX ou IGN RGE ALTI, échantillons relief par leg, trous conservés. Pentes entre paires renseignées et espacées 20–2000m avec couverture ; consultation choisit un point existant, pas mesure live.

Relief séparé ne remplit pas tous les vertices ; densité/espacement disponibles mais pas garantie d'exactitude terrain. map-v2 interpolation intraleg = calcul, pas mesure. Aucun maximum de pente réel garanti.

Sources : `engine-core/src/main/kotlin/com/programmesport/RouteProfile.kt:6`, `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:887`, `connectors/src/main/kotlin/com/programmesport/RouteService.kt:488`
Contrats : docs/contracts/MAP-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## terrain — Terrain, attributs et inconnus

IGN portions/steps et BRouter tags surface/access/smoothness/grades/passages, distances/provenance gardées. Correction Work existante conserve longueur du segment sans attribut, sans décaler le suivant.

Attribut absent reste inconnu ; relief ne déduit ni nature, ni technicité, ni ouverture. Aucune donnée météo/neige ou inspection terrain live.

Sources : `engine-core/src/main/kotlin/com/programmesport/RouteMath.kt:217`, `engine-core/src/main/kotlin/com/programmesport/BicycleRoutes.kt:9`, `app-ui/src/main/kotlin/com/programmesport/adaptive/RouteTerrainDetails.kt:34`
Contrats : docs/contracts/ROUTE-SAFETY-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## current-progress — Progression actuellement raccordée

Projection conservative stateless sur géométrie réelle : point/segment/distance trace/incertitude/progression/étape/restant. Approximation, faible précision, stale, off-route et crossings explicitement suspendus ; gaps n'inventent pas remaining/next.

O(N) par fix et projections de stops ; travail Default dans l'hôte. Progression géométrique ≠ distance parcourue. Pas de continuité d'historique, turn-by-turn, demi-tour ou persistance du guidage.

Sources : `engine-core/src/main/kotlin/com/programmesport/OutdoorProgress.kt:48`, `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:67`
Contrats : docs/OUTDOOR-LOCALISATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## map-v2-candidate — Index carte/profil et moteur candidats

RouteIndex borné, antiméridien/hautes latitudes, interpolation intraleg, camera/POI/accessibility/simplifier et événements typés (dont waypoint drag) disponibles.

Ni dependency/import dans app-ui, ni implementation Android OutdoorMapEngine ; événements d'interface ne prouvent pas les gestures. Claude libre d'adopter/adapter/supplanter.

Sources : `map-v2/src/main/kotlin/com/programmesport/map/RouteIndex.kt:31`, `map-v2/src/main/kotlin/com/programmesport/map/OutdoorMapEngine.kt:15`
Contrats : docs/contracts/MAP-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## navigation-v2-candidate — Navigation stateful candidate

Continuité, next leg, turns géométriques, off-route/drift/reacquiring, gaps/proven remaining et startHintM ; quality/time/fix sources distinguées.

Pas raccordé au GPS/app-ui, tests positions simulées/replay sur route publique. Aucun signal vocal/sensor/service/persistance réel. Seuils non calibrés Galaxy, retour vers trace n'est pas chemin routé.

Sources : `navigation-v2/src/main/kotlin/com/programmesport/navigation/RouteNavigator.kt:29`, `navigation-v2/src/main/kotlin/com/programmesport/navigation/NavigationModel.kt:40`
Contrats : docs/contracts/NAVIGATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## safety-v2-candidate — Confidence/praticabilité candidate

Sépare validité géométrie et verdicts adaptés/inconnus/difficiles/incompatibles/restreints. Raisons sourcées IGN/BRouter/terrain complet, proximité offline = inférence ; relief fenêtres cartographiques.

Pas dependency/hôte Android actuel ; ne promet jamais route sûre. Sources publiques historiques, pas conditions actuelles. Signaux absents/couverture insuffisante restent unknown.

Sources : `route-safety-v2/src/main/kotlin/com/programmesport/safety/SegmentConfidence.kt:13`, `route-safety-v2/src/main/kotlin/com/programmesport/safety/SafetyModel.kt:25`
Contrats : docs/contracts/ROUTE-SAFETY-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## feedback-persistence — Signalements : interface et mémoire

FeedbackKind/SegmentFeedback/provenance/time et matching géométrique existent ; store de laboratoire en mémoire. Les reports ne doivent pas effacer une interdiction source.

Aucun store chiffré durable ni UI collecte ni sync. Si adopté, Work doit fournir stockage privé/suppression, pas inventer confiance ou promesse.

Sources : `route-safety-v2/src/main/kotlin/com/programmesport/safety/SafetyModel.kt:143`, `route-safety-v2/src/main/kotlin/com/programmesport/safety/SafetyModel.kt:149`
Contrats : docs/contracts/ROUTE-SAFETY-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## gpx-current — GPX import/export Android actuel

Import UTF-8 GPX1.0/1.1 borné, tracks/routes/segments, altitude source ; pas entités/DTD/XML externe/links. Export GPX complet avec stops/noms échappés, sans timestamp de réalisation ; SAF CreateDocument explicitement confirmé.

Waypoints/metadata/extensions/timestamps import ignorés, pas transformés en activité ; imports répétés ont nouveaux UUID, pas dédup identité. Pas extraction de chemins/archives. Audits anciens non relancés intégralement.

Sources : `engine-core/src/main/kotlin/com/programmesport/GpxImport.kt:15`, `engine-core/src/main/kotlin/com/programmesport/RouteMath.kt:352`, `app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt:1075`
Contrats : docs/contracts/ROUTE-EXPORT-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## export-v2-candidate — Formats et handoff candidats

GPX track/route et GeoJSON, stats, simplification explicite, noms et plan de handoff système ; adapters propriétaires déclarent leurs conditions.

Non raccordé app-ui ; pas ACTION_SEND/FileProvider ni envoi montre réel. TCX/FIT, compte/SDK/licence et protocole appareil restent décisions ouvertes.

Sources : `route-export-v2/src/main/kotlin/com/programmesport/export/RouteExport.kt:76`, `route-export-v2/src/main/kotlin/com/programmesport/export/DeviceHandoff.kt:57`
Contrats : docs/contracts/ROUTE-EXPORT-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## public-routes — Catalogue de parcours publics

Journal privé paginé de parcours confirmés et fixtures publiques de tests ; pas de catalogue distribué/public ni publication automatique.

Ne pas présenter les fixtures comme parcours accessibles ou autorisés aujourd'hui.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt:76`
Contrats : docs/contracts/ROUTE-EXPORT-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## network-cache — Transport, cache et provenance

Allowlist HTTPS IGN/BRouter et tuiles IGN/OSM, pas redirects implicites ; limites bytes/time, User-Agent, conditional requests. Responses cache 32MiB/512 ; fallback Canvas tiles 64MiB/2048 + TTL7j ; images≤512px.

Cache SDK natif différent du TileCache Canvas, budget natif pas prouvé ici. Cache opportuniste ≠ package offline ; logs/URLs privées exclus. Pas de Nominatim, Google ou serveur de parcours.

Sources : `connectors/src/main/kotlin/com/programmesport/MapNetworkPolicy.kt:7`, `connectors/src/main/kotlin/com/programmesport/MapTileHttp.kt:17`, `app-ui/src/main/kotlin/com/programmesport/adaptive/SafeTileImages.kt:11`, `connectors/src/main/kotlin/com/programmesport/RouteService.kt:20`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## legacy-claims — Anciennes conclusions superseded

Les anciennes conclusions « aucun GPS », « pas de renderer Android » et « retirer fine/coarse » ne décrivent plus le produit actuel. GeoJSON/GL-JS Chromium historiques ne prouvent toujours pas MapLibre Android.

Ne pas restaurer ces décisions ni supprimer permissions foreground actives. Les limites physiques P46 restent ouvertes.

Sources : `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt:67`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:38`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md, docs/OUTDOOR-LOCALISATION-V2.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.

## performance-bounds — Budgets prouvés et coûts restant ouverts

Routes/GPX jusqu'à 20000 points, étapes 16, profil échantillonné 180/leg ; pages et viewport offline bornés, labels POI 16, cache positions d'étapes nettoyé. Cas structurants exécutés, temps CPU observés sans seuil scientifique.

Alternatives successives accumulées sans cap dans RouteCollection.merge ; JSON style/viewport préparé sur Main actuel. Nesting polygon est quadratique en nombre d'anneaux (avec scans des arêtes), simplifier candidat worst-case quadratique. Pas de preuve de fuite native/GPU/batterie ; WC-OUTDOOR-C03 garde ces limites ouvertes, sans tronquer silencieusement une capacité.

Sources : `connectors/src/main/kotlin/com/programmesport/RouteCollection.kt:24`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:231`, `app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt:354`, `data-local/src/main/kotlin/com/programmesport/OfflineMapStore.kt:134`
Contrats : docs/contracts/MAPLIBRE-EVALUATION.md
Dernière exécution locale liée : 2026-10-09T19:26:06.996283Z ; CURRENT_TARGETED_LOCAL_EXECUTION ; CURRENT_SOURCE_REVIEW.
