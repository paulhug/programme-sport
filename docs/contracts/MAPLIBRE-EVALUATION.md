# Évaluation MapLibre — Outdoor V2 (chantier C)

> Rédigée le 2026-10-07 contre le HEAD Work `b8f60a3`, qui a **déjà intégré** MapLibre Native
> Android 13.6.1 (`MapLibreRouteRenderer.kt`). Cette évaluation ne refait donc pas l'intégration :
> elle mesure ce qui est mesurable hors appareil, vérifie le style réel de Work avec l'outil officiel,
> signale les risques constatés et propose les compléments du module `:map-v2`.
>
> Niveaux de vérification (loi IV) : style **validé** par le validateur officiel ; rendu **exécuté**
> avec MapLibre GL JS (même spécification de style) dans un Chromium logiciel ; dépendance Android
> **inspectée** (AAR téléchargé de Maven Central). **Rien n'a été exécuté sur Android ni sur Galaxy** :
> fluidité GPU, mémoire, démarrage et autonomie restent à mesurer sur l'appareil.

![Style de Work, style V2 clair, style V2 sombre sur le trek public réel (fonds raster retirés : réseau coupé)](previews/map-v2-styles.png)

## Décision

**Adopter — avec quatre conditions bloquantes avant la prochaine bêta.** MapLibre Native résout
le moteur de rendu (GPU, styles déclaratifs, couches, caméra, collisions de libellés) que le Canvas
Compose maison ne pouvait pas égaler ; l'intégration de Work est saine sur l'essentiel (transport
réseau protégé, aucun paquet hors ligne natif, journal natif coupé, style local, cycle de vie
relayé, mémoire basse). Mais l'état actuel de la dépendance casse deux garde-fous du projet :

| # | Condition | Pourquoi | Correctif proposé (chez Work) |
| --- | --- | --- | --- |
| 1 | **Retirer les permissions que la bibliothèque injecte** | Le manifeste de `org.maplibre.gl:android-sdk:13.6.1` déclare `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`. Le manifeste de l'application (b8f60a3) ne les retire pas. `tools/audit_apk_security.py` exige l'**égalité exacte** avec sa liste autorisée (contrôle `permissions_allowlist`) : le prochain APK signé échouera, et l'application déclarerait la localisation sans en avoir besoin (loi XI-12). | `<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" tools:node="remove"/>`, idem `ACCESS_COARSE_LOCATION` et `ACCESS_WIFI_STATE` (`ACCESS_NETWORK_STATE` est déjà autorisé) |
| 2 | **Choisir la variante graphique en connaissance de cause** | L'artefact `android-sdk` 13.x est la variante **Vulkan** : `<uses-feature android:name="android.hardware.vulkan.version" android:required="true"/>`. Sans effet pour un APK installé à la main, mais un appareil sans Vulkan 1.0 ne peut pas afficher la carte. La variante `android-sdk-opengl` (même API, même version) n'a pas cette exigence et ses bibliothèques sont 16 % plus légères. | Garder Vulkan si la recette Galaxy le valide, sinon `android-sdk-opengl:13.6.1` ; dans les deux cas, mesurer sur l'appareil |
| 3 | **Borner le poids des bibliothèques natives** | Aucun `abiFilters` dans `app-ui/build.gradle.kts` : les **4 ABI** sont embarquées. Mesuré sur l'AAR : 48,9 Mo de `.so` (Vulkan) / 41,0 Mo (OpenGL), stockés non compressés avec l'empaquetage moderne (ou ≈ 17,6 / 14,7 Mo compressés). L'APK Run52 pesait 94,7 Mo. | `ndk { abiFilters += "arm64-v8a" }` pour l'APK utilisateur (Galaxy = arm64) : + 12,8 Mo (Vulkan) ou + 10,8 Mo (OpenGL) seulement ; vérifier que l'audit APK et les autres bibliothèques natives (LiteRT) le supportent |
| 4 | **Mesurer sur Galaxy** avant de supprimer le rendu Canvas | Le repli Robolectric de Work prouve un parcours, pas un rendu GPU ; ce laboratoire non plus. | Protocole ci-dessous |

### Statut des conditions au HEAD Work `eb058ea` (2026-10-07 18:17 +0200)

| # | Statut | Constat (lecture seule du manifeste et de `app-ui/build.gradle.kts`) |
| --- | --- | --- |
| 1 | **Résolue** | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_WIFI_STATE` retirées par `tools:node="remove"` ; liste de l'audit APK non élargie. À confirmer sur le prochain APK signé. |
| 2 | **Tranchée par Work** | Vulkan conservé mais rendu facultatif (`android.hardware.vulkan.version` `required="false"`), repli local si le chargement natif échoue. L'alternative OpenGL (`android-sdk-opengl`, −16 % de natif) reste disponible si la recette Galaxy le demande. |
| 3 | **Ouverte** | Toujours aucun `abiFilters` : quatre ABI, +48,9 Mo non compressés. |
| 4 | **Ouverte** | Aucune mesure Galaxy publiée ; Work l'écrit lui-même (« à éprouver sur Galaxy avant toute affirmation de fluidité »). |

## Ce que MapLibre résout / ne résout pas

| Besoin (directive V2 §35–38) | MapLibre | Commentaire |
| --- | --- | --- |
| Fluidité pan/zoom, caméra animée, rotation/inclinaison | **Oui** (GPU natif) | Rotation et inclinaison désactivées par Work ; à garder ainsi tant qu'aucun usage ne les justifie |
| Style clair/sombre déclaratif, halo de tracé, couches | **Oui** | Style JSON ; `MapStyleV2` propose un thème sombre avec les mêmes identifiants de couches |
| POI hiérarchisés, pas de nuage de libellés | **Oui** (collisions, `symbol-sort-key`) | Le style de Work n'utilise pas encore de priorité : `PoiHierarchy` + `symbol-sort-key` |
| Libellés sans requête réseau | **Partiel** | Pas de polices distantes : Work dessine les libellés en bitmaps locaux (bonne décision) ; texte natif impossible sans `glyphs` |
| Grandes géométries | **Oui** (simplification interne geojson-vt) | La préparation du GeoJSON reste côté application : mesurée ci-dessous |
| Hors ligne | **Non, volontairement** | `OfflineManager` téléchargerait des tuiles interactives IGN/OSM en masse (interdit) ; Work garde ses paquets WFS chiffrés sous Licence Ouverte, rendus en GeoJSON local — correct |
| Relief ombré, courbes de niveau | **Partiel** | Disponibles en raster IGN (`RELIEF`, `CONTOURS`) ; un relief `raster-dem` exigerait une source DEM sous licence compatible, non retenue |
| Profil synchronisé avec la carte | **Hors périmètre de MapLibre** | Logique applicative : `RouteIndex` / `RouteProfile` (ci-dessous) |
| Accessibilité | **Non** | Une carte GPU n'est pas lisible par un lecteur d'écran : `RouteAccessibility` fournit l'équivalent textuel |
| Inventer un segment | **Jamais** | Les tronçons restent des entités séparées, sans jonction ; vérifié sur le trek réel |

## Mesures faites ici

| Mesure | Résultat | Où |
| --- | --- | --- |
| Validateur officiel `@maplibre/maplibre-gl-style-spec` 26.4.4 | **6/6 styles valides** : V2 clair, V2 sombre, V2 hors ligne, et le style **réel** de Work (IGN seul, toutes couches, hors ligne) extrait en lecture seule de `b8f60a3` | `run_lab.sh` |
| Contrôles de confidentialité du projet (`StyleLint`) | 6/6 conformes : aucune police, sprite, TileJSON ni GeoJSON distant ; hôtes de tuiles = `MapNetworkPolicy` | `StyleLintCli` |
| Rendu MapLibre GL JS 6.13.0 (Chromium, WebGL logiciel, réseau coupé) | 3/3 rendus sans erreur, `idle` atteint en ≈ 230–270 ms ; **indicatif seulement** (logiciel, bureau) | `render.mjs` |
| Trek public réel (5 tronçons, 5 339 points, 51,7 km) | index carte↔profil construit en **1,4 ms** ; carte → profil **17 µs** par toucher ; profil → carte **0,3 µs** | `MapBench` (JVM) |
| GeoJSON de l'itinéraire | 112,6 Ko en 5–6 ms ; simplifié au zoom 12 (tolérance 6,8 m) : **17,1 Ko** (−85 %) en ≈ 2 ms | `MapBench` |
| Poids natif MapLibre 13.6.1 | Vulkan : 12,8 / 9,5 / 13,2 / 13,4 Mo (arm64 / armv7 / x86 / x86_64) ; OpenGL : 10,8 / 7,9 / 11,0 / 11,2 Mo | AAR Maven Central |

## Protocole de mesure sur Galaxy (à exécuter par le propriétaire ou Work)

1. APK avec les conditions 1–3 ; vérifier `permissions_allowlist` et la liste des permissions dans
   les réglages Android (aucune localisation).
2. Trek public (5 tronçons) puis le trek réel du propriétaire : ouverture de la carte à froid
   (chrono jusqu'au tracé visible), 30 s de pan/zoom continus (Profil GPU d'Android : images
   > 16 ms), mémoire `dumpsys meminfo` avant/après, retour arrière et réouverture.
3. Paquet hors ligne le plus gros autorisé (30 000 objets) : pan sur la zone, mêmes mesures.
4. Thème sombre, police 130 %, animations désactivées : caméra sans animation, libellés lisibles.
5. Comparer au rendu Canvas actuel sur les mêmes gestes avant de le retirer.

## Ce que `:map-v2` apporte à l'intégration de Work

- `RouteIndex` / `RouteProfile` : synchronisation carte ↔ profil sur la géométrie complète (pas
  seulement 180 échantillons), recherche spatiale, **gestion explicite des passages répétés**
  (le trek public repasse par Ceillac : la position choisie suit le curseur du profil au lieu du
  premier passage trouvé), aucune altitude interpolée d'un tronçon à l'autre, D+/D- identiques à
  `RouteMath.ascent`, total refusé si un tronçon n'a pas de relief.
- `CameraPlanner` : cadrage Web Mercator avec marges asymétriques (feuille basse), durée 0 ms en
  réduction d'animations.
- `RenderSimplifier` : simplification de rendu bornée par le zoom, extrémités, étapes et extrêmes
  d'altitude conservés.
- `PoiHierarchy` : rangs (sommets, lacs, refuges, hameaux…), budget de libellés identique à
  `OfflineMapDrawing.kt`, intitulés génériques exclus.
- `MapStyleV2` + `StyleLint` : thème sombre, étapes typées, curseur de profil, priorité des
  libellés, mêmes identifiants que le style de Work ; contrôles de confidentialité.
- `RouteAccessibility` et `MapTapRouter` : équivalent textuel et routage du toucher avec tolérance
  de 48 dp convertie en mètres.
