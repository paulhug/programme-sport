PRÉPARATION WORK — NON NORMATIVE

# Sources et dépendances Outdoor observées le 9 octobre 2026

Les hosts, URL littérales, versions et constantes sont régénérés dans
`docs/generated/outdoor-2027/inventory.json`. Cette revue des documents fournisseurs est
datée ; une licence de données ne vaut ni disponibilité du service ni autorisation de bulk
sur son serveur de tuiles. Aucun asset propriétaire récupéré et aucun fournisseur changé.

| Dépendance / source réelle | Usage présent | Licence / attribution / offline |
|---|---|---|
| MapLibre Native `org.maplibre.gl:android-sdk:13.6.1` | MapView Android ; artifact actuel Vulkan ; quatre ABI | [BSD 2 clauses](https://github.com/maplibre/maplibre-native/blob/main/LICENSE.md), notices du binaire à conserver. [Backends officiels](https://maplibre.org/maplibre-native/docs/book/platforms/android/android-rendering-backends.html). Le SDK ne concède pas les droits sur les fonds. Pas d'OfflineManager bulk dans l'app. |
| `data.geopf.fr/wmts` | Plan IGN V2, orthophotos, relief/shadow, courbes, pente ≥30°, hiver | Attribution IGN dans le shell ; Petzl lorsque couche hiver. Zooms/couverture par `MapLayer`. [CGU Géoplateforme](https://cartes.gouv.fr/cgu/) et métadonnées propres à chaque couche ; ne pas extrapoler la licence d'un produit à tous les autres. Usage actuel visible, pas bulk raster. |
| `tile.openstreetmap.org/{z}/{x}/{y}.png` | Fond OSM interactif | [Policy officielle](https://operations.osmfoundation.org/policies/tiles/) : attribution visible, User-Agent identifié, cache/conditional requests ; bulk/prefetch et « télécharger une zone offline » interdits sur ce serveur. Cache de visites déjà vues distinct d'un package. |
| Données OpenStreetMap / BRouter | Géométrie vélo et tags accès/surfaces/passages | [ODbL et attribution](https://www.openstreetmap.org/copyright) ; source stockée `BRouter · © contributeurs OpenStreetMap (ODbL)`. Réponse de routage ne prouve pas conditions actuelles. |
| `brouter.de/brouter` | Service de calcul vélo, pas moteur BRouter embarqué | Code amont [MIT](https://github.com/abrensch/brouter/blob/master/LICENSE). Cette licence du code n'est pas une garantie de service ni un SLA ; pas de moteur routable dans les packs WFS. |
| `data.geopf.fr/geocodage` | Completion/search/nearby depuis départ explicite | Même frontière IGN/CGU, résultats bornés ; pas Nominatim ni GPS live implicite. Pas de recherche géocodée offline promise. |
| API itinéraire IGN, ressource `bdtopo-pgr` | Calcul RUN/WALK, legs et formes métier | Source/version/computedAt gardés dans route ; pas de garantie de libre accès par simple calcul géométrique. Cache privé opportuniste, pas une API offline. |
| API altitude IGN, `ign_rge_alti_wld` | Relief échantillonné, distinct de l'altitude GPS | Source RGE ALTI ; coordonnées des points de la route demandée explicitement. Modèle cartographique, résolution/espacement à interpréter, jamais mesure exacte actuelle. |
| `data.geopf.fr/wfs/ows`, BD TOPO V3 + courbes | Douze couches vectorielles extraites dans rectangle+marge, pages `.omap` chiffrées | Métadonnées du package : IGN / Licence Ouverte 2.0. [RGE publié par IGN](https://www.data.gouv.fr/datasets/referentiel-a-grande-echelle-rge), [diffusion officielle](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/diffusion/). WFS/extraction n'est pas scraping OSM ni téléchargement de tout WMTS. |
| Topo25 chez IGN | Lien externe explicite depuis le centre affiché, accord distinct si caméra privée | Aucun SCAN25 propriétaire embarqué/téléchargé. [Accès SCAN](https://cartes.gouv.fr/aide/fr/partenaires/ign/representations-cartographiques-souveraines/creation-cles-donnees-scan/hash-acces-donnees-scan/) possède ses propres conditions ; la page externe décide l'accès. |

IGN fournit des API et métadonnées par jeu : accès public et droits de réutilisation sont
deux questions séparées. Limites/rate limits changent avec le service ; les délais et budgets
du transport Work sont des garde-fous locaux, pas une promesse de quota amont.

Les attributions actuelles viennent de `NativeMap.kt`, non des boutons d'attribution SDK
désactivés : IGN/Géoplateforme, IGN/Petzl selon couche, OSM avec lien copyright, offline
IGN/Licence Ouverte. Claude peut réécrire leur présentation en conservant l'information
visible et les obligations du fournisseur. Cette observation locale n'est pas une revue
juridique exhaustive ni une preuve de lisibilité réelle sur appareil.
