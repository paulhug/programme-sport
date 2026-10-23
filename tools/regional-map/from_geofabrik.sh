#!/bin/sh
# Produit une archive PMTiles depuis un extrait Geofabrik.
# Ne pas appeler tile.openstreetmap.org ni vector.openstreetmap.org.
# Licence des données : ODbL 1.0, © contributeurs OpenStreetMap.
#
#   tools/regional-map/from_geofabrik.sh fr-queyras
#   tools/regional-map/from_geofabrik.sh it-courmayeur-vallees
#   tools/regional-map/from_geofabrik.sh nz-aoraki-hooker
#   tools/regional-map/from_geofabrik.sh all
#
# Le PBF reste dans REGIONAL_SRC (défaut /tmp/regional-src).
# L'archive sort dans REGIONAL_OUT (défaut build/regional), hors historique Git.
set -eu
cd "$(dirname "$0")/../.."
exec python3 tools/regional-map/build_region.py "$@"
