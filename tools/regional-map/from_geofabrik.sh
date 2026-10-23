#!/bin/sh
# Produit une archive PMTiles depuis un extrait Geofabrik.
# Ne pas appeler tile.openstreetmap.org ni vector.openstreetmap.org.
# Licence des données : ODbL 1.0, © contributeurs OpenStreetMap.
#
#   tools/regional-map/from_geofabrik.sh fr-queyras
#   tools/regional-map/from_geofabrik.sh it-courmayeur-vallees
#   tools/regional-map/from_geofabrik.sh nz-aoraki-hooker
#   tools/regional-map/from_geofabrik.sh all
#   REGIONAL_SRC=/chemin/pbf tools/regional-map/from_geofabrik.sh --offline all
#
# Le PBF reste dans REGIONAL_SRC (défaut /tmp/regional-src).
# Un PBF local non vide est réutilisé sans requête réseau ; --offline refuse
# toute source manquante. --refresh-source remplace explicitement le cache.
# Date = snapshot déclaré par l'en-tête PBF, obligatoire (pas la date du fichier).
# Zoom maximal 17 par défaut ; --max-zoom 16 ou 15 est un choix explicite.
# L'archive sort dans REGIONAL_OUT (défaut build/regional), hors historique Git.
set -eu
cd "$(dirname "$0")/../.."
exec python3 tools/regional-map/build_region.py "$@"
