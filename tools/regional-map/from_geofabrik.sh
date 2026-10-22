#!/bin/sh
# Prépare une archive depuis un extrait Geofabrik déjà téléchargé.
# Ne pas appeler tile.openstreetmap.org ni vector.openstreetmap.org.
# Licence des extraits : ODbL 1.0, © contributeurs OpenStreetMap.
#
# Exemples de sources, sans les télécharger ici (nord-ouest Italie ~593 Mio,
# Nouvelle-Zélande ~405 Mio, octobre 2026) :
#   https://download.geofabrik.de/europe/italy/nord-ovest-latest.osm.pbf
#   https://download.geofabrik.de/australia-oceania/new-zealand-latest.osm.pbf
#
# Découpe, si osmium est installé :
#   osmium extract -b 6.93,45.79,7.04,45.85 nord-ovest-latest.osm.pbf -o courmayeur.osm.pbf
#   osmium export courmayeur.osm.pbf -o courmayeur.osm
# Puis :
#   python3 tools/regional-map/compact_osm.py courmayeur.osm it-courmayeur \
#     --title "Courmayeur" --bbox 6.93,45.79,7.04,45.85 -o it-courmayeur.json
#
# Cet environnement n'a pas exécuté osmium : les archives de test viennent de
# l'API /api/0.6/map, bornée, documentée dans REGIONAL-MAP-20261023.md.
if ! command -v osmium >/dev/null 2>&1; then
  echo "osmium absent : la découpe PBF n'est pas lancée. Aucune tuile n'est téléchargée." >&2
  exit 2
fi
echo "osmium présent. Passez l'extrait et la boîte en arguments du bloc ci-dessus." >&2
exit 2
