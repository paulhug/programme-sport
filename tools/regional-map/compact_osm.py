#!/usr/bin/env python3
"""Réduit un extrait OSM XML (api/0.6/map) vers le JSON lu par les tests.

Ne pas appeler tile.openstreetmap.org ni vector.openstreetmap.org.
Exemple, une seule boîte, User-Agent identifié :

  curl -A 'ProgrammeSport/0.5.0 (regional atlas)' \
    -o courmayeur.osm \
    'https://api.openstreetmap.org/api/0.6/map?bbox=6.93,45.79,7.04,45.85'
  python3 tools/regional-map/compact_osm.py courmayeur.osm it-courmayeur \
    --title "Courmayeur, Val Ferret et Val Vény" \
    --bbox 6.93,45.79,7.04,45.85 \
    --source-date DATE_SOURCE_ISO_8601 \
    -o engine-core/src/test/resources/regional/it-courmayeur.json

Les noms d'éditeurs OSM ne sont pas copiés. Licence des données : ODbL.
La date du snapshot source doit être attestée par le fournisseur : ni la date
du fichier local ni la modification la plus récente d'un objet ne la remplacent.
"""
import argparse
from datetime import datetime, timezone
import json
import xml.etree.ElementTree as ET

ROADS = {
    "motorway", "trunk", "primary", "secondary", "tertiary", "unclassified",
    "residential", "service", "living_street", "motorway_link", "trunk_link",
    "primary_link", "secondary_link", "tertiary_link",
}
PATHS = {"path", "footway", "track", "bridleway", "cycleway", "steps", "via_ferrata", "pedestrian"}


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("osm")
    parser.add_argument("slug")
    parser.add_argument("--title", required=True)
    parser.add_argument("--bbox", required=True, help="ouest,sud,est,nord")
    parser.add_argument("--source-date", required=True, help="date ISO 8601 avec fuseau du snapshot source, attestée par le fournisseur")
    parser.add_argument("-o", required=True)
    args = parser.parse_args()
    try:
        source_date = datetime.fromisoformat(args.source_date.replace("Z", "+00:00"))
        if source_date.tzinfo is None:
            raise ValueError("fuseau absent")
        source_date = source_date.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")
    except ValueError:
        parser.error("--source-date doit être la date attestée du snapshot source, au format ISO 8601 avec fuseau")
    west, south, east, north = (float(part) for part in args.bbox.split(","))
    nodes: dict[str, tuple[float, float]] = {}
    lines = []
    places = []
    newest = ""
    for _, el in ET.iterparse(args.osm, events=("end",)):
        if el.tag not in {"node", "way"}:
            continue
        tags = {tag.get("k"): tag.get("v") for tag in el.findall("tag")}
        if el.tag == "node":
            lat, lon = float(el.get("lat")), float(el.get("lon"))
            nodes[el.get("id")] = (lat, lon)
            kind = None
            if tags.get("natural") == "peak":
                kind = "peak"
            elif tags.get("tourism") == "alpine_hut":
                kind = "alpine_hut"
            elif tags.get("amenity") == "drinking_water":
                kind = "drinking_water"
            if kind and south <= lat <= north and west <= lon <= east:
                drink = tags.get("drinking_water")
                places.append({
                    "kind": kind,
                    "name": tags.get("name"),
                    "lat": lat,
                    "lon": lon,
                    "drinking": drink if drink in {"yes", "no"} else None,
                })
                newest = max(newest, el.get("timestamp") or "")
        else:
            highway, waterway = tags.get("highway"), tags.get("waterway")
            if highway in ROADS:
                layer, kind = "roads", highway
            elif highway in PATHS:
                layer, kind = "paths", highway
            elif waterway in {"stream", "river"}:
                layer, kind = "water", waterway
            else:
                layer = kind = None
            if layer:
                segments = []
                points = []
                for node in el.findall("nd"):
                    point = nodes.get(node.get("ref"))
                    if not point:
                        if len(points) >= 2:
                            segments.append(points)
                        points = []
                        continue
                    points.append([round(point[0], 6), round(point[1], 6)])
                if len(points) >= 2:
                    segments.append(points)
                # Un nœud manquant coupe le trait. Les morceaux ne sont pas reliés.
                name = tags.get("name") or tags.get("name:fr") or tags.get("ref")
                for segment in segments:
                    if len(segment) < 2:
                        continue
                    if any(south <= p[0] <= north and west <= p[1] <= east for p in segment):
                        lines.append({"layer": layer, "kind": kind, "name": name, "pts": segment})
                        newest = max(newest, el.get("timestamp") or "")
        el.clear()
    document = {
        "slug": args.slug,
        "titleFr": args.title,
        "west": west,
        "south": south,
        "east": east,
        "north": north,
        "license": "ODbL-1.0",
        "attribution": "© contributeurs OpenStreetMap",
        "dataDate": source_date,
        "dataDateKind": "source-extract",
        "methodFr": (
            "Extrait brut OSM /api/0.6/map, converti localement en PMTiles. Pas un serveur de tuiles. "
            "Date de l'extrait source fournie explicitement à la conversion ; "
            "ce n'est pas la dernière modification des objets affichés."
        ),
        "lines": lines,
        "places": places,
    }
    with open(args.o, "w", encoding="utf-8") as handle:
        json.dump(document, handle, ensure_ascii=False, separators=(",", ":"))
    print(args.slug, "lines", len(lines), "places", len(places), "date source", source_date,
          "dernière modification des lieux/voies sélectionnés avant simplification MVT", newest)


if __name__ == "__main__":
    main()
