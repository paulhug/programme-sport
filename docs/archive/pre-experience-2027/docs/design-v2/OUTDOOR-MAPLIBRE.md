> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/design-v2/OUTDOOR-MAPLIBRE.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `3aacdd194042e58ca0eb97469d84c9de3e2a9e8a`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/design-v2/OUTDOOR-MAPLIBRE.md), pas depuis ce dossier d’archive.

---

# Outdoor V2 — moteur spécialisé et frontières conservées

Évaluation du 7 octobre 2026. Le Canvas historique était utilisé pour le rendu, la caméra,
les gestes et les libellés. Le nouveau chemin normal sur Android adopte **MapLibre Native Android
13.6.1**, piloté depuis Compose avec `AndroidView` : texture GPU, pan/zoom/inertie, caméra animée,
style déclaratif local, halos, couches et géométries de route existantes. Kotlin/Compose, les
services de calcul et les archives restent les mêmes.

## Choix mesuré

- [MapLibre Native Android](https://maplibre.org/maplibre-native/android/examples/) est le moteur
  Android établi ; l'artefact Maven officiel 13.6.1 téléchargé mesure **18 451 147 octets**.
  Ce chiffre est la taille de l'AAR, pas une mesure de taille installée ni de performance Galaxy.
- L'artefact `android-sdk` 13.6.1 embarque le backend **Vulkan**, selon la
  [documentation du moteur](https://maplibre.org/maplibre-native/android/examples/data/rendering-engine/).
  Il ne contient pas un deuxième backend OpenGL. Le manifeste rend cette capacité facultative
  pour l'application ; un chargement natif impossible conserve le secours local explicite.
  Le rendu Vulkan et ses pilotes restent à éprouver sur Galaxy avant toute affirmation de fluidité.
- [MapLibre Compose](https://maplibre.org/maplibre-compose/) 0.19 expose les mêmes capacités mais
  annonce explicitement une API encore instable. Son nouveau runtime et ses packs offline
  ajouteraient une deuxième politique de stockage. Le bridge Native évite cette migration inutile.
- [ModuleProvider](https://maplibre.org/maplibre-native/android/api/-map-libre%20-native%20-android/org.maplibre.android/-module-provider/index.html)
  permet d'injecter le transport HTTP. Le module du produit refuse tous les styles, glyphes,
  sprites et hôtes distants hors des tuiles exactes publiées IGN/OSM. Il réutilise `MapTileHttp` :
  HTTPS, hôtes autorisés, aucun redirect, taille bornée, deadline et annulation.
- Les dépendances POM déclarées sont geojson/turf 6.0.1, gestes 0.0.4, fragment 1.8.9, okhttp
  4.12.0, timber 5.0.1, interpolator 1.0.0 et des versions Kotlin/annotation/coroutines déjà utilisées.
  Le graphe résolu et les checksums doivent être contrôlés dans le gate par le responsable du lot.
- Licence [BSD 2-Clause](https://github.com/maplibre/maplibre-native/blob/main/LICENSE.md) ; les notices
  tierces et cette licence sont distribuées sous assets/third-party. Le fichier officiel
  platform/android/LICENSE.md du tag android-v13.6.1 est conservé intégralement dans
  MapLibre-Android-13.6.1-NOTICES.md (licences des composants Java et natifs).

## Frontières de confidentialité et de données

Le style est construit localement. Il ne contient aucun service tiers de styles, fonts, sprites
ni télémétrie. Les routes/points/objets WFS restent des GeoJSON en mémoire. Aucun export de trace
vers un moteur distant n'est ajouté. Les requêtes de fond se déclenchent uniquement après le choix
explicite existant ; retirer ce choix annule les requêtes actives. Prefetch, journal d'actions et
packs offline du SDK sont désactivés. OSMF ne sert jamais de téléchargement offline.
Une transition de consentement réinstalle le style pour relancer immédiatement les tuiles
visibles, sans attendre le retry interne du SDK ; pan/zoom ne réinstalle pas le style.
Les changements de viewport WFS mettent à jour les sources GeoJSON en place : les couches,
la caméra et le tracé restent installés pendant l'exploration locale.
La verbosité des logs natifs est désactivée : les échecs de ressources peuvent sinon inclure une
URL de tuile et révéler une zone géographique. Le statut produit reste disponible sans URL.
Les permissions GPS fine/grossière et lecture Wi-Fi introduites par le manifeste de la bibliothèque
sont retirées au merge : Outdoor utilise les points choisis, sans composant de suivi de position.
L'audit APK conserve sa liste de permissions stricte ; elle n'est pas élargie pour la dépendance.

Les paquets de carte IGN WFS existants restent chiffrés, bornés et chargés par viewport. Native ne
remplace ni SQLCipher ni le stockage des originaux. Les anneaux polygonaux conservent leurs trous ;
les tracés sont des LineStrings **séparées par segments sources**, jamais une ligne reconstruite
entre segments. Un profil sélectionne un point existant et souligne ce même point sur la carte.

## Parcours

Les trois intentions sont de grandes cibles visibles : Boucle, A → B, Trek multiétapes. Les variantes
circuit/aller-retour, la réorganisation accessible et le drag existant restent accessibles.
L'accueil Outdoor et les zones téléchargées utilisent le langage Signature V2. La carte se concentre
sur le trajet, avec halo, marqueurs, contrôles flottants et recadrage. Les libellés utilisent des bitmaps de texte créés sur l’appareil, avec collision gérée par le SDK ;
les lieux sont inspectables par toucher. Le profil est inspectable par
toucher/glisser et relié au curseur cartographique. Les valeurs d'altitude restent celles de la source.
Les revêtements sont des barres tactiles calculées uniquement sur les distances terrain fournies,
avec accès/passages détaillés et inconnues explicites. Les fiches de lieux recentrent la carte ;
les identifiants de la source sont repliés sous Sources et diagnostic. Les tronçons du trek,
réussites et erreurs possèdent leurs propres surfaces sans modification de la géométrie.

Audit des acquis métier : `RouteItineraryTest` couvre les culs-de-sac non justifiés, leur jitter de
8 m, les étapes obligatoires et l'aller-retour volontaire. Le moteur écarte les branches non
justifiées au-delà de max(60 m, 1,5 % de distance) et les boucles comportant plus de 30 % de
tronçons répétés. L'heuristique piétonne tolère 20 m ; le vélo conserve la comparaison de sommets
afin de ne pas confondre des branches parallèles. Il ne s'agit pas d'une preuve exhaustive de
non-retracement avec tous les échantillonnages fournisseurs. `RouteOrderedServiceTest` couvre
la conservation/reprise des tronçons valides sans nouveaux appels, et `RoutePublicTrekTest` les
cinq géométries IGN réelles, 51 796 m, sans jonction fabriquée. Ces comportements sont conservés.

## Vérification et limites honnêtes

`MapLibreTransportTest` exerce les refus réels sans consentement, de packs natifs en masse et de
styles distants même lorsque le fond est autorisé. `MapLibreStyleTest` couvre les segments séparés, l'absence d'URL distante dans le style local,
les seules tuiles autorisées et les trous des polygones. Les suites historiques restent à exécuter :
MapGestureTest, MapLayersTest, OfflineMapJourneyTest, RoutePublicTrekTest et contrôles de route.

Robolectric ne fournit pas le contexte GPU d'un appareil : le Canvas conservé est un **rendu de
secours réel** du même tracé et des mêmes fonds, utilisé aussi si le chargement de la bibliothèque
native est impossible. Il ne constitue pas une preuve GPU. La compilation/gate et la recette Galaxy
restent des niveaux distincts. La vitesse de rendu, les gestes AndroidView dans la page défilable,
les textures, la consommation mémoire/batterie et le mode avion doivent être vérifiés sur Galaxy.

Compatibilité ELF mesurée dans l’AAR officiel : les trois segments PT_LOAD des bibliothèques
arm64-v8a et x86_64 sont alignés sur 16 384 octets ; les bibliothèques 32 bits le sont sur 4 096.
Le contrôle de l’APK final reste nécessaire pour l’alignement ZIP, les autres bibliothèques et le
package complet. La licence BSD officielle est incluse sous assets/third-party pour sa distribution.
