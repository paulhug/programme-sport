# Cartes régionales Outdoor 2027

Trois extraits OpenStreetMap réels préparés par Grok (`35f8ad3b38317419916d58fc00bd805756873cab`), intégrés sur `codex/studio-coach-20261020`. Fichiers PMTiles v3, tuiles vectorielles MVT gzip, zooms **12 à 17**. Ils sont importés à la demande ; l’application ne les télécharge pas automatiquement.

| Fichier à télécharger | Couverture préparée (ouest, sud → est, nord) | Octets |
| --- | --- | ---: |
| [fr-queyras.pmtiles](fr-queyras.pmtiles) — Guillestre, Ceillac, haut Queyras | 6.60, 44.52 → 7.10, 44.92 | 6 456 437 |
| [it-courmayeur-vallees.pmtiles](it-courmayeur-vallees.pmtiles) — Courmayeur, Val Vény, Val Ferret | 6.78, 45.73 → 7.08, 45.90 | 1 610 586 |
| [nz-aoraki-hooker.pmtiles](nz-aoraki-hooker.pmtiles) — village Mount Cook, Hooker, Tasman | 170.02, −43.78 → 170.25, −43.55 | 631 380 |

Une ancienne version de Queyras doit être remplacée en important à nouveau le fichier ci-dessus (empreinte actualisée ci-dessous).

Sur GitHub, ouvrir le fichier puis **Download raw file**. L’accès au dépôt privé est nécessaire. Conserver l’extension `.pmtiles` et transférer le fichier sur le téléphone si le téléchargement a été effectué sur ordinateur.

Dans Outdoor, ouvrir les options de carte, choisir **Importer une archive régionale**, puis sélectionner le fichier dans le sélecteur Android. Attendre la fin de la vérification : seule une archive marquée **Prête** est utilisable. Choisir **Afficher cette région**, puis **Centrer sur la région** pour déplacer volontairement la carte. Les chemins détaillés sont présents jusqu’au zoom 17 ; les noms proches du centre sont lus localement et dessinés avec la police du téléphone, sans téléchargement de glyphes.

Le changement de fond et la réouverture conservent le parcours prévu et la trace mesurée. Hors de l’emprise préparée, l’absence de carte régionale reste explicite. Un remplacement refusé conserve l’archive précédente. Les plafonds restent 64 Mio par fichier, 256 Mio et vingt zones au total, partagés avec les zones IGN. Les fichiers ne sont pas inclus dans l’APK utilisateur.

## Provenance et réserve sur les dates

Sources déclarées à la livraison : extraits Geofabrik `provence-alpes-cote-d-azur-261022.osm.pbf`, `nord-ovest-261022.osm.pbf`, `new-zealand-261022.osm.pbf`. Données **© contributeurs [OpenStreetMap](https://www.openstreetmap.org/copyright)**, sous [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/), distribution source par [Geofabrik](https://download.geofabrik.de/).

**Aucune géométrie ni métadonnée n’a été régénérée.** Courmayeur et Aoraki sont inchangés. Queyras a été réindexé : sa racine de 39 732 octets dépassait la limite PMTiles v3 de 16 257 octets ; elle mesure maintenant 60 octets et pointe vers six feuilles bornées. Ses 24 139 entrées, ses tuiles gzip et ses métadonnées sont conservées à l’identique. Seule son organisation binaire et son empreinte changent. Leur champ `dataDate` a été calculé avant filtrage régional : il peut désigner la dernière modification d’un objet ailleurs dans l’extrait Geofabrik. Il ne prouve ni la dernière modification de la région ni la date du snapshot source. L’application affiche donc cette valeur comme **date déclarée, portée non vérifiée** (Queyras : `2026-10-22T20:21:10Z` ; Courmayeur : `2026-10-22T20:18:35Z` ; Aoraki : `2026-10-22T20:17:14Z`).

Le lecteur et le générateur prennent en charge un niveau de feuilles borné ; l’index racine respecte les premiers 16 Kio. La consultation des noms ne charge que les feuilles nécessaires à sa fenêtre, sans parcourir toutes les tuiles.

Le pipeline corrigé enregistre désormais la date du snapshot attestée par l’en-tête PBF (`osmosis_replication_timestamp`, `dataDateKind=source-extract`) et refuse une source sans date. La dernière modification des lieux/voies sélectionnés reste une statistique séparée, avant simplification et filtrage par zoom ; elle n’est pas présentée comme la date des objets affichés. Les sources PBF n’étant pas disponibles dans l’environnement d’intégration, cette correction n’a pas été appliquée rétroactivement aux trois archives.

Pour une future régénération avec les PBF en cache (`paca.osm.pbf`, `nord-ovest.osm.pbf`, `new-zealand.osm.pbf`), Python avec `osmium`, Java et Gradle disponibles :

```sh
REGIONAL_SRC=/chemin/pbf tools/regional-map/from_geofabrik.sh --offline all
```

La sortie est dans `build/regional/`, zoom 17 par défaut. Un cache non vide est réutilisé sans requête réseau ; `--refresh-source` demande explicitement son renouvellement. Aucun repli silencieux vers un zoom inférieur. Une génération refusée préserve la sortie précédente. Avant de remplacer ces fichiers publiés, relever les nouvelles empreintes et dates source.

## Empreintes SHA-256

```text
5d661f83e7e15bea46cbc70f56bba3c8e97e7972803d30f9b86971022d295807  fr-queyras.pmtiles
41ec73296894246e12e82d088d400976cb2db800ac2ac224676d6f5e3001a3e8  it-courmayeur-vallees.pmtiles
5bcca087e5471c3e0e2898ab56d850bd8fd62fdb4a72274d8bdaacf2f4afde7d  nz-aoraki-hooker.pmtiles
```

Les traits sont simplifiés selon le zoom et coupés aux limites des tuiles ; les interruptions ne sont pas reliées artificiellement. Aucune altitude, courbe de niveau ou difficulté n’est ajoutée. La couverture de la boîte n’atteste pas l’exhaustivité des chemins. Une carte présente ne fournit pas un calcul d’itinéraire hors ligne, un point d’eau n’atteste pas sa potabilité et un refuge n’atteste pas son ouverture.

## Réception ciblée

Réception réussie sur `da43c624a917d3e631fcf367b35384079addb048` : [40004486150](https://github.com/paulhug/programme-sport/actions/runs/40004486150), huit tests régionaux existants et un scénario Android existant couvrant les trois archives. Import/empreintes, réouverture du magasin, échec d’import préservant l’existant et refus de corruption, commandes de zoom 15→16→17, noms et libellés locaux au zoom 17, changement de fond et conservation du parcours prévu et de la trace mesurée sont reçus. Les trois captures natives ont été inspectées. Zéro demande SDK pendant le zoom et premier rendu régional nommé ; après passage au raster, demandes refusées comptées et transport toujours désactivé.

Le résultat du sélecteur Android est intercepté dans ce scénario ; le bouton, le callback, la lecture du fournisseur et la publication sont exécutés. L’interface du sélecteur système/OEM, le redémarrage complet du processus et un Galaxy physique restent à vérifier. Les limites de provenance ci-dessus restent applicables.
