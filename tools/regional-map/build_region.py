#!/usr/bin/env python3
"""Archive PMTiles régionale depuis un PBF Geofabrik.

Aucun appel à tile.openstreetmap.org ni vector.openstreetmap.org.
Le PBF est téléchargé une fois, puis découpé localement.
Une géométrie qui quitte la marge est coupée : les bouts ne sont pas joints.
"""
from __future__ import annotations

import argparse
import json
import os
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(os.environ.get("REGIONAL_SRC", "/tmp/regional-src"))
OUT = Path(os.environ.get("REGIONAL_OUT", ROOT / "build" / "regional"))
UA = "ProgrammeSport/2027 (regional archive; one Geofabrik extract per area)"

ROADS = {
    "motorway", "trunk", "primary", "secondary", "tertiary", "unclassified",
    "residential", "service", "living_street", "motorway_link", "trunk_link",
    "primary_link", "secondary_link", "tertiary_link",
}
PATHS = {"path", "footway", "track", "bridleway", "cycleway", "steps", "via_ferrata", "pedestrian"}
WATER = {"river", "stream", "canal"}

REGIONS = {
    "fr-queyras": {
        "title": "Queyras : Guillestre, Ceillac et le haut massif",
        "url": "https://download.geofabrik.de/europe/france/provence-alpes-cote-d-azur-latest.osm.pbf",
        "cache": "paca.osm.pbf",
        "bbox": (6.60, 44.52, 7.10, 44.92),
        "expect": ("Guillestre", "Ceillac"),
    },
    "it-courmayeur-vallees": {
        "title": "Courmayeur, Val Vény et Val Ferret",
        "url": "https://download.geofabrik.de/europe/italy/nord-ovest-latest.osm.pbf",
        "cache": "nord-ovest.osm.pbf",
        "bbox": (6.78, 45.73, 7.08, 45.90),
        "expect": ("Courmayeur", "Val Ferret"),
    },
    "nz-aoraki-hooker": {
        "title": "Aoraki / Mount Cook : village, Hooker et Tasman",
        "url": "https://download.geofabrik.de/australia-oceania/new-zealand-latest.osm.pbf",
        "cache": "new-zealand.osm.pbf",
        "bbox": (170.02, -43.78, 170.25, -43.55),
        "expect": ("Hooker", "Mount Cook"),
    },
}


def inside(lat: float, lon: float, box: tuple[float, float, float, float]) -> bool:
    west, south, east, north = box
    return south <= lat <= north and west <= lon <= east


def classify(tags) -> tuple[str, str] | None:
    highway = tags.get("highway")
    waterway = tags.get("waterway")
    if highway in ROADS:
        return "roads", highway
    if highway in PATHS:
        return "paths", highway
    if waterway in WATER:
        return "water", waterway
    return None


def place_kind(tags) -> str | None:
    if tags.get("natural") == "peak":
        return "peak"
    if tags.get("tourism") == "alpine_hut":
        return "alpine_hut"
    if tags.get("amenity") == "drinking_water":
        return "drinking_water"
    if tags.get("place") in {"town", "village", "hamlet"}:
        return tags.get("place")
    return None


def label(tags) -> str | None:
    for key in ("name", "name:fr", "ref"):
        value = tags.get(key)
        if value:
            return value
    return None


def download(url: str, dest: Path) -> str:
    dest.parent.mkdir(parents=True, exist_ok=True)
    head = urllib.request.Request(url, method="HEAD", headers={"User-Agent": UA})
    with urllib.request.urlopen(head, timeout=60) as response:
        final = response.geturl()
        expected = response.headers.get("Content-Length")
    expected_n = int(expected) if expected and str(expected).isdigit() else None
    if dest.is_file() and expected_n is not None and dest.stat().st_size == expected_n:
        print(f"cache {dest.name} {expected_n} {final}", flush=True)
        return final
    partial = dest.with_suffix(dest.suffix + ".partial")
    request = urllib.request.Request(url, headers={"User-Agent": UA})
    print(f"téléchargement {final} -> {dest.name}", flush=True)
    with urllib.request.urlopen(request, timeout=120) as response, partial.open("wb") as handle:
        while True:
            chunk = response.read(1024 * 1024)
            if not chunk:
                break
            handle.write(chunk)
    if expected_n is not None and partial.stat().st_size != expected_n:
        raise SystemExit(f"taille inattendue {partial.stat().st_size} != {expected_n}")
    partial.replace(dest)
    return final


def extract(pbf: Path, spec: dict, source_url: str) -> tuple[Path, dict]:
    import osmium

    west, south, east, north = spec["bbox"]
    margin = 0.02
    loose = (west - margin, south - margin, east + margin, north + margin)
    strict = (west, south, east, north)
    lines: list[dict] = []
    places: list[dict] = []
    newest = ""

    class Handler(osmium.SimpleHandler):
        def node(self, node):
            nonlocal newest
            if node.timestamp:
                newest = max(newest, str(node.timestamp))
            if not node.location.valid():
                return
            lat, lon = node.location.lat, node.location.lon
            if not inside(lat, lon, strict):
                return
            kind = place_kind(node.tags)
            if not kind:
                return
            drink = node.tags.get("drinking_water")
            places.append({
                "kind": kind,
                "name": label(node.tags),
                "lat": round(lat, 6),
                "lon": round(lon, 6),
                "drinking": drink if drink in {"yes", "no"} else None,
            })

        def way(self, way):
            nonlocal newest
            if way.timestamp:
                newest = max(newest, str(way.timestamp))
            found = classify(way.tags)
            if not found:
                return
            layer, kind = found
            segments: list[list[list[float]]] = []
            current: list[list[float]] = []
            touched = False
            for node in way.nodes:
                if not node.location.valid() or not inside(node.lat, node.lon, loose):
                    if len(current) >= 2:
                        segments.append(current)
                    current = []
                    continue
                current.append([round(node.lat, 6), round(node.lon, 6)])
                if inside(node.lat, node.lon, strict):
                    touched = True
            if len(current) >= 2:
                segments.append(current)
            if not touched:
                return
            name = label(way.tags)
            for segment in segments:
                if any(inside(point[0], point[1], strict) for point in segment):
                    lines.append({"layer": layer, "kind": kind, "name": name, "pts": segment})

    handler = Handler()
    print(f"lecture {pbf.name}", flush=True)
    handler.apply_file(str(pbf), locations=True, idx="sparse_file_array")
    if not lines and not places:
        raise SystemExit("aucune géométrie dans l'emprise")
    newest = newest.replace(" ", "T").replace("+00:00", "Z")
    document = {
        "slug": spec["slug"],
        "titleFr": spec["title"],
        "west": west,
        "south": south,
        "east": east,
        "north": north,
        "license": "ODbL-1.0",
        "attribution": "© contributeurs OpenStreetMap",
        "dataDate": newest,
        "methodFr": (
            "Extrait Geofabrik découpé localement sur l'emprise, sans serveur de tuiles. "
            "Les traits sont simplifiés selon le zoom puis coupés au bord des dalles ; "
            "un trou n'est pas refermé. Pas d'altitude, de courbe ni de cotation ajoutée."
        ),
        "lines": lines,
        "places": places,
    }
    OUT.mkdir(parents=True, exist_ok=True)
    compact = OUT / f"{spec['slug']}.json"
    compact.write_text(json.dumps(document, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    counts: dict[str, int] = {}
    for item in lines:
        counts[item["layer"]] = counts.get(item["layer"], 0) + 1
    print(
        spec["slug"], "lines", len(lines), "places", len(places),
        "layers", counts, "date", newest, "json", compact.stat().st_size, flush=True,
    )
    names = [item.get("name") or "" for item in lines + places]
    missing = [token for token in spec["expect"] if not any(token.lower() in name.lower() for name in names)]
    if missing:
        sample = [name for name in names if name and any(part in name.lower() for part in ("ceil", "guill", "queyras", "hooker", "ferret"))][:12]
        raise SystemExit(f"noms attendus absents {missing} ; aperçu {sample}")
    return compact, {"newest": newest, "lines": len(lines), "places": len(places), "layers": counts, "source": source_url}


def build_pmtiles(spec: dict, compact: Path) -> None:
    output = OUT / f"{spec['slug']}.pmtiles"
    for max_zoom in (17, 16, 15):
        if output.exists():
            output.unlink()
        command = [
            "./gradlew", ":engine-core:regionalArchive",
            f"-PregionalInput={compact}",
            f"-PregionalOutput={output}",
            "-PregionalMinZoom=12",
            f"-PregionalMaxZoom={max_zoom}",
            "-PregionalExpect=" + ",".join(spec["expect"]),
            "--no-daemon", "--max-workers=2", "--no-problems-report",
        ]
        print("gradle", " ".join(command[-4:]), flush=True)
        completed = subprocess.run(command, cwd=ROOT)
        if completed.returncode == 0 and output.is_file():
            print(f"archive {output} zoom 12-{max_zoom}", flush=True)
            return
        if completed.returncode != 3:
            raise SystemExit(completed.returncode or 1)
        print(f"zoom {max_zoom} hors budget, essai inférieur", flush=True)
    raise SystemExit("l'archive ne tient pas dans 64 Mio même au zoom 15")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("region", nargs="*", default=["fr-queyras"])
    args = parser.parse_args()
    chosen = list(REGIONS) if args.region == ["all"] else args.region
    for slug in chosen:
        if slug not in REGIONS:
            raise SystemExit(f"région inconnue {slug}")
        spec = dict(REGIONS[slug])
        spec["slug"] = slug
        final = download(spec["url"], CACHE / spec["cache"])
        compact, stats = extract(CACHE / spec["cache"], spec, final)
        build_pmtiles(spec, compact)
        stats["bbox"] = spec["bbox"]
        stats["title"] = spec["title"]
        (OUT / f"{slug}.stats.json").write_text(json.dumps(stats, ensure_ascii=False, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
