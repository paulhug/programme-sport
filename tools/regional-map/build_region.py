#!/usr/bin/env python3
"""Archive PMTiles régionale depuis un PBF Geofabrik.

Aucun appel à tile.openstreetmap.org ni vector.openstreetmap.org.
Le PBF est téléchargé une fois, puis découpé localement.
Une géométrie qui quitte la marge est coupée : les bouts ne sont pas joints.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import os
import subprocess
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


def download(url: str, dest: Path, *, offline: bool = False, refresh: bool = False) -> str:
    # A local PBF is a usable snapshot even when the provider is unreachable.
    # Its filename or length cannot establish that it matches today's -latest URL.
    if not refresh and dest.is_file() and dest.stat().st_size > 0:
        print(f"source locale {dest} ({dest.stat().st_size} octets)", flush=True)
        return dest.resolve().as_uri()
    if offline:
        raise SystemExit(f"PBF local absent ou vide : {dest} ; aucun téléchargement en mode --offline")
    dest.parent.mkdir(parents=True, exist_ok=True)
    partial = dest.with_suffix(dest.suffix + ".partial")
    request = urllib.request.Request(url, headers={"User-Agent": UA})
    print(f"téléchargement {url} -> {dest.name}", flush=True)
    try:
        with urllib.request.urlopen(request, timeout=120) as response, partial.open("wb") as handle:
            final = response.geturl()
            expected = response.headers.get("Content-Length")
            expected_n = int(expected) if expected and str(expected).isdigit() else None
            while True:
                chunk = response.read(1024 * 1024)
                if not chunk:
                    break
                handle.write(chunk)
        size = partial.stat().st_size
        if size == 0 or (expected_n is not None and size != expected_n):
            raise SystemExit(f"taille inattendue {size} (attendue : {expected_n})")
        partial.replace(dest)
    finally:
        partial.unlink(missing_ok=True)
    return final


def extract(pbf: Path, spec: dict, source_url: str) -> tuple[Path, dict]:
    import osmium

    # The PBF snapshot timestamp describes its source, independently of zoom
    # filtering, simplification and MVT quantisation performed by the builder.
    reader = osmium.io.Reader(str(pbf))
    try:
        source_date = reader.header().get("osmosis_replication_timestamp")
    finally:
        reader.close()
    if not source_date:
        raise SystemExit("date de l'extrait source absente de l'en-tête PBF (osmosis_replication_timestamp) ; archive non générée")
    try:
        parsed_date = datetime.fromisoformat(source_date.replace("Z", "+00:00"))
        if parsed_date.tzinfo is None:
            raise ValueError("fuseau absent")
        source_date = parsed_date.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")
    except ValueError as exc:
        raise SystemExit(f"date de l'extrait source PBF invalide : {source_date}") from exc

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
            if node.timestamp:
                newest = max(newest, str(node.timestamp))

        def way(self, way):
            nonlocal newest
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
                    if way.timestamp:
                        newest = max(newest, str(way.timestamp))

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
        "dataDate": source_date,
        "dataDateKind": "source-extract",
        "methodFr": (
            "Extrait Geofabrik découpé localement sur l'emprise, sans serveur de tuiles. "
            "Date de l'extrait source (en-tête PBF, osmosis_replication_timestamp) ; "
            "ce n'est pas la dernière modification des objets affichés. "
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
        "layers", counts, "date source", source_date, "json", compact.stat().st_size, flush=True,
    )
    names = [item.get("name") or "" for item in lines + places]
    missing = [token for token in spec["expect"] if not any(token.lower() in name.lower() for name in names)]
    if missing:
        sample = [name for name in names if name and any(part in name.lower() for part in ("ceil", "guill", "queyras", "hooker", "ferret"))][:12]
        raise SystemExit(f"noms attendus absents {missing} ; aperçu {sample}")
    return compact, {
        "sourceSnapshotDate": source_date,
        "newest": newest,
        "newestMeaning": "Dernière modification des nœuds retenus comme lieux et des voies retenues comme traits dans l'extrait compact, avant filtrage par zoom, simplification et quantification MVT. Les dates des nœuds servant uniquement à la géométrie ne sont pas agrégées ; pas une date des objets effectivement affichés.",
        "lines": len(lines), "places": len(places), "layers": counts, "source": source_url,
    }


def build_pmtiles(spec: dict, compact: Path, max_zoom: int = 17) -> None:
    output = OUT / f"{spec['slug']}.pmtiles"
    candidate = OUT / f"{spec['slug']}.candidate.pmtiles"
    try:
        candidate.unlink(missing_ok=True)
        command = [
            "./gradlew", ":engine-core:regionalArchive",
            f"-PregionalInput={compact}",
            f"-PregionalOutput={candidate}",
            "-PregionalMinZoom=12",
            f"-PregionalMaxZoom={max_zoom}",
            "-PregionalExpect=" + ",".join(spec["expect"]),
            "--no-daemon", "--max-workers=2", "--no-problems-report",
        ]
        print("gradle", " ".join(command[-4:]), flush=True)
        completed = subprocess.run(command, cwd=ROOT)
        if completed.returncode == 0 and candidate.is_file():
            candidate.replace(output)
            print(f"archive {output} zoom 12-{max_zoom}", flush=True)
            return
        raise SystemExit(completed.returncode or 1)
    finally:
        candidate.unlink(missing_ok=True)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("region", nargs="*", default=["fr-queyras"])
    parser.add_argument("--max-zoom", type=int, choices=(15, 16, 17), default=17, help="zoom maximal explicite ; aucun repli automatique vers une carte moins détaillée")
    source_mode = parser.add_mutually_exclusive_group()
    source_mode.add_argument("--offline", action="store_true", help="utiliser uniquement les PBF de REGIONAL_SRC, sans réseau")
    source_mode.add_argument("--refresh-source", action="store_true", help="remplacer les PBF en cache par un téléchargement complet")
    args = parser.parse_args()
    chosen = list(REGIONS) if args.region == ["all"] else args.region
    for slug in chosen:
        if slug not in REGIONS:
            raise SystemExit(f"région inconnue {slug}")
        spec = dict(REGIONS[slug])
        spec["slug"] = slug
        final = download(spec["url"], CACHE / spec["cache"], offline=args.offline, refresh=args.refresh_source)
        compact, stats = extract(CACHE / spec["cache"], spec, final)
        build_pmtiles(spec, compact, args.max_zoom)
        stats["bbox"] = spec["bbox"]
        stats["title"] = spec["title"]
        stats["requestedSource"] = spec["url"]
        stats["minZoom"] = 12
        stats["maxZoom"] = args.max_zoom
        (OUT / f"{slug}.stats.json").write_text(json.dumps(stats, ensure_ascii=False, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
