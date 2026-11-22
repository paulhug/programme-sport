# D48 — Noto OpenFreeMap embarqué, lot à réceptionner

Aucune édition centrale, Gradle, ADB, signature ni rendu SDK natif exécuté. Aucun glyph/SDF n'est fabriqué. Les GET directs `tiles.openfreemap.org` et `assets.openfreemap.com` ont été refusés par le proxy CONNECT403 ; les vrais fichiers ont été reçus par le connecteur GitHub en base64 depuis l'upstream officiel de la distribution OFM, pas un miroir inventé.

## Livrables

- `d48-noto-source.patch` : six fichiers texte, dont nouveau helper `BundledMapGlyphs.kt`, cinq méthodes Robolectric SDK34/36 dans `BundledMapGlyphsTest.kt`, notices/OFL, et quatre petits hunks de `MapLibreRouteRenderer.kt` (installation du helper, propriété configurée, lecture avant cache). Aucun hunk `routeMapStyle`/contraste.
- `d48-noto-assets.tar.gz` : **33 fichiers réguliers** sous `app-ui/src/main/assets/map-glyphs/openfreemap-v1/`, 30PBF +3licences upstream exactes. `assets-sha256.json` donne la liste exhaustive/pins. Root peut l'appliquer séparément, en contrôlant cette liste et les SHA ; le patch texte ne contient pas les binaires.
- `RECEIPT.json` : SHA du patch et de l'archive, source centrale observée, états non qualifiés.
- `source-manifest.json`, `received-assets.json` : dépôt/ref/gitblobSHA, taille et SHA256 de chaque fichier reçu ; gitblobSHA vérifiés sur les octets décodés.
- `VALIDATION.json`, `validate-upstream-glyphs.py` : décodage indépendant du protobuf réel, IDs uniques/dans la plage, nom upstream inchangé, métriques/bitmap SDF cohérents, codes réellement présents (pas une génération). Contrôle déjà exécuté avec succès.
- `ofm-font-source-proof.json` : copie de la provenance déjà reçue ; OFM `fonts/collect.sh` prend les fichiers MapLibre Noto.

Ordre d'intégration root : vérifier les pins ; appliquer le patch source ; extraire seulement les 33 chemins listés dans `assets-sha256.json` ; vérifier tous leurs SHA ; compilation et tests ciblés lors du banc root disponible. `apply --check` est passé sur le central observé ; aucune application réalisée ici. Classe ciblée : `com.programmesport.adaptive.BundledMapGlyphsTest` (5méthodes×SDK34/36, **préparées/non exécutées**). Elle nécessite les vrais assets joints.

## Couverture exacte et licence

Pour **chacun** de Noto Sans Regular, Bold, Italic : `0-255`, `256-511`, `512-767`, `768-1023`, `7680-7935`, `8192-8447`, `8448-8703`, `11264-11519`, `42752-43007`, `43776-44031`.

Cela couvre les glyphes upstream présents dans Latin de base/supplément/ExtendedA/B, IPA et signes combinatoires, Latin ExtendedAdditional/C/D/E, ponctuation/symboles voisins. Des codes de ces plages n'ont pas de glyph : **pas de Latin étendu complet ni de couverture mondiale/Unicode/CJK annoncée**. Décodage acquis : **1477 codes présents par style**, 30PBF, **1 897 204 octets**. Le témoin `Expérience 2027 · Saint-Étienne · L’Haÿ-les-Roses · Cœur · Œuilly · € 12,5 – 24 m` est entièrement présent dans les trois ensembles, notamment accents/ligatures/apostrophe U+2019 et espace fine insécable **U+202F**.

Fichiers reçus sans modification de `maplibre/demotiles` ref `601ae60796ceceda2cbd2ed3d2ea92d17a84be4b`, chemins `font/Noto Sans ...`. Les fontstacks du PBF contiennent aussi les fallback Noto upstream ; ils ne sont ni tronqués ni renommés. Les dossiers et demandes produit gardent les trois vrais noms Noto. OFL1.1 intégrale, conservée à côté de chaque style + copie docs et notices dans les assets de l'application. Aucune nouvelle dépendance produit ni hôte ajouté.

## Admission, hors ligne et tests

Le helper n'accepte que les URL glyphes déjà permises par `VectorBasemapSource.resource`, puis choisit un chemin à partir d'une table fermée de 30 SHA. Lecture bornée192Kio ; fichier reçu le plus grand139322octets. Un fichier embarqué corrompu/manquant ne devient jamais une réponse ni un repli réseau silencieux. Un autre bloc non embarqué reste sur la voie existante, soumise au consentement. Pas de lecture de chemins fournis librement, pas de data URI/host alternatif.

Dans `GuardedTileRequest`, la lecture locale arrive **après** l'identité du propriétaire vivant, la garde d'URL et le refus bulk ; elle est inscrite dans la même vie de requête que le cache local, même avec réseau désactivé. Annulation/fermeture de vue, purge et vérification finale de propriétaire restent en place. Les réponses locales sont no-store, zéro octet téléchargé ; pas d'HTTP requalifié en transfert réel. Les glyphes (locaux ou distants) sont exclus des compteurs de progression/état du fond géographique : un glyph200 ne peut plus effacer un refus403 d’une tuile ou annoncer des tuiles reçues. Les diagnostics HTTP réels restent distincts et conservés. Les cinq tests couvrent les 30PBF exacts, les chemins refusés, corruption/budget, vraie requête offline avec fetch interdit et refus403/received0 conservés, et fermeture du propriétaire pendant lecture retardée. Le témoin de fermeture **lit seulement** le Job privé réel pour joindre sa terminaison ; il n'injecte aucun état et ne se contente pas d'une pause avant d'affirmer absence de callback tardif.

## Limite séparée signalée à root

Ce lot rend les demandes de glyphes OFM fonctionnelles hors ligne. Il ne change pas le chemin historique des **étiquettes locales/régionales en bitmaps** : `MapLibreRouteRenderer` y charge encore SpaceGrotesk500/700 et ce style n'émet pas `glyphs`. Root a été prévenu qu'il faut recevoir séparément le raccord de ces labels à Noto (symboles SDK +glyphes ou vraies fontes Noto compatibles). Ne pas prétendre que ce seul lot clôt toute la décision typographique D48, ni qu'il donne un visa esthétique/GL physique.
