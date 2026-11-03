# D47 — source et style vectoriels candidats

Base `eaacc6d4`, direction Claude `099a19b0` (D46/D47). Les deux styles sont candidats au visa visuel de Claude.
Choix : OpenFreeMap public pour le fond en ligne, sans clé/compte/abonnement. Aucun engagement de disponibilité (pas de SLA).
Conditions consultées le 03/11/2026 : [service](https://openfreemap.org/), [guide mobile](https://openfreemap.org/quick_start/), [conditions du 14/10/2026](https://openfreemap.org/tos/), [confidentialité](https://openfreemap.org/privacy/).
Le service annonce absence de quota pour vues/requêtes en ligne ; il reçoit implicitement les zones demandées. Les erreurs peuvent journaliser IP/URL7jours, incidents sécurité30jours ; Cloudflare peut intervenir.
Téléchargement explicite hors ligne : plafond annoncé «3 000 tuiles ou50MB», au plus4requêtes parallèles et User-Agent propre à l'app. Au-delà : accord fournisseur préalable, aucune prise de contact effectuée.
Par prudence, un futur téléchargement public devra respecter les DEUX plafonds3 000/50 000 000octets ; ces constantes ne lancent aucun téléchargement.
Le cache de navigation persistant500Mo demandé par D47 est distinct d'un téléchargement offline ; ne pas découper artificiellement un gros téléchargement pour contourner les conditions.
Les cartes régionales PMTiles existantes restent la voie hors ligne substantielle ; pas de collecte massive du serveur rasterOSM public.

Source technique primaire : [OpenFreeMap README, FAQ Tile versions](https://github.com/hyperknot/openfreemap#tile-versions), [style officiel pour glyphes/schéma](https://github.com/hyperknot/openfreemap-styles/blob/main/styles/liberty/style.json).
Tuiles directes `/planet/latest/{z}/{x}/{y}.pbf`, zoom0–14 puis surzoom natif ; glyphes uniquement NotoSansRegular, plages256caractères. Aucun style, sprite ou TileJSON distant : aucune autorité d'URL transitive.
Attribution conservée dans la source MapLibre : OpenFreeMap, OpenMapTiles et contributeursOpenStreetMap, avec liens. Le renderer doit aussi la rendre visible (son attributionSDK était désactivée).
[PMTiles](https://docs.protomaps.com/pmtiles/) est un format, pas une source gratuite prête à héberger : distant il nécessite hébergement/Range et budget, local il est déjà intégré. Aucun nouvel hébergement souscrit.
Les PMTiles régionaux actuels ont les couches personnalisées`water/roads/paths/places`, distinctes du schémaOpenMapTiles ; leur style existant est conservé, aucune compatibilité fictive.

API : `VectorBasemapStyle.fragments(dark,resource)` → sources/layers/glyphs ; insérer avant IGN et overlays privés. IDs préfixés`basemap-`. `resource` doit appliquer le ticket de vue aux deux templates.
`VectorBasemapSource.resource(url)` doit être appelé sur chaque vraie requête après retrait du ticket propriétaire ; hôteHTTPS exact, aucun redirect/query/fragment/userinfo, taille max2MiB(PBF)/1MiB(glyphes).
Les styles sont originaux ; aucune copie de style tiers. Clair/sombre, végétation/eau/bâtiments/routes/sentiers et noms français puis locaux. Aucun contour/relief fictif : OpenFreeMap ne fournit pas deDEM.
Les garanties de transport (annulation/revocation, compteurs, taille pendant lecture et refus de redirection) restent au raccord Outdoor, pas remplacées par ce contrat pur.

Qualification locale : compilation Kotlin2.4.20/JVM17 sous Java21 (nouvelles classes seules),3JUnit/3PASS ; validateur officiel MapLibre style-spec26.5.1 : zéro erreur clair/sombre. Classes/types réels, aucune stubs. Logs, JSON et empreintes runtime/sources joints. Aucun Android, réseau de tuiles, capture, FPS ou cache matériel mesuré.

Endpoints confirmés dans [configuration officielle `c469c2d`, PBF](https://github.com/hyperknot/openfreemap/blob/c469c2deb88dc4a53b0834b61eada9322b67a6b6/linux_host/linux_host_lib/nginx_config_gen.py#L297) : `/planet/latest/...` est servi par `try_files` interne, sans redirection externe ; [glyphes, alias local](https://github.com/hyperknot/openfreemap/blob/c469c2deb88dc4a53b0834b61eada9322b67a6b6/linux_host/nginx_templates/static_blocks.conf#L7) et substitution du domaine dans`common.conf`L36. Preuve de configuration, pas réponse de production observée.
