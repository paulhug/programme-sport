#!/usr/bin/env python3
"""Check actual class definitions in the unminified Preview DEX, not string mentions.

This is a packaging check, not proof of Galaxy permission, successful Samsung reads
or native map rendering on a physical device.
"""
import argparse
import hashlib
import json
from pathlib import Path
import struct
import zipfile

REQUIRED = {
    "Lcom/samsung/android/sdk/health/data/HealthDataStore;",
    "Lcom/programmesport/healtharchive/samsung/SdkSamsungReadTransport;",
    "Lcom/programmesport/adaptive/SamsungReadSession;",
    "Lcom/programmesport/healtharchive/AndroidHealthConnectArchiveTransport;",
    "Lcom/programmesport/adaptive/HealthConnectDataImport;",
    "Lcom/programmesport/healtharchive/HealthDataStore;",
    "Lcom/programmesport/healtharchive/EventIdentityResolver;",
    "Lcom/programmesport/healtharchive/EventMetricResolver;",
    "Lcom/programmesport/healtharchive/ActivityTimeline;",
    "Lcom/programmesport/healtharchive/HealthEvidenceAnalysis;",
    "Lcom/programmesport/adaptive/HealthWindowPrivacy;",
    "Lcom/programmesport/adaptive/SamsungDataImport;",
    "Lcom/programmesport/healtharchive/HealthImportFailure;",
    "Lcom/programmesport/healtharchive/ArchivePagePartitioner;",
    "Lcom/programmesport/healtharchive/HealthCorrections;",
    "Lcom/programmesport/healtharchive/HealthPortableStore;",
    "Lcom/programmesport/PortableHealthBackup;",
    "Lcom/programmesport/adaptive/HealthArchiveOverviewKt;",
    "Lcom/programmesport/adaptive/HealthBackupPanelKt;",
    "Lcom/programmesport/adaptive/HealthBackupScreenKt;",
    "Lcom/programmesport/adaptive/HealthEpisodeCorrectionsKt;",
    "Lcom/programmesport/healtharchive/HealthBrowseProjection;",
    "Lcom/programmesport/healtharchive/HealthTimeAudit;",
    "Lcom/programmesport/adaptive/HealthArchiveNavigationKt;",
    "Lcom/programmesport/AssistantHealthRequests;",
    "Lcom/programmesport/AssistantHealthAnalysis;",
    "Lcom/programmesport/adaptive/AssistantHealthArchive;",
    "Lcom/programmesport/RouteItinerary;",
    "Lcom/programmesport/RouteQuality;",
    "Lcom/programmesport/OfflineMapService;",
    "Lcom/programmesport/OfflineMapStore;",
    "Lcom/programmesport/adaptive/OfflineMapFiles;",
    "Lcom/programmesport/adaptive/OfflineRouteController;",
    "Lcom/programmesport/adaptive/OfflineMapPanelKt;",
    # Run52 product implementations must be present, not only named in strings.
    "Lcom/programmesport/adaptive/ProductHomeScreensKt;",
    # Progrès 2027 remplace ProgressHomeScreen (contrat PROGRESS-2027) : même exigence de présence réelle.
    "Lcom/programmesport/adaptive/Progress2027Kt;",
    "Lcom/programmesport/adaptive/ProductComponentsKt;",
    "Lcom/programmesport/adaptive/ProductActivityVisualsKt;",
    "Lcom/programmesport/adaptive/AssistantContextPickerKt;",
    "Lcom/programmesport/healtharchive/HealthDashboard;",
    "Lcom/programmesport/ChartSampling;",
    "Lcom/programmesport/RouteSegments;",
    "Lcom/programmesport/AssistantSelectedContext;",
    "Lcom/programmesport/AssistantContextSelection;",
}

# Stable, non-inlined class definitions in the unminified Preview. Source SHA and
# the full gate establish the revision; these checks establish actual packaging.
REQUIRED_V2 = {
    "Lcom/programmesport/adaptive/SignatureV2Kt;",
    "Lcom/programmesport/adaptive/BodyMapKt;",
    "Lcom/programmesport/adaptive/ExerciseDetailsKt;",
    "Lcom/programmesport/adaptive/HealthMetricReadingKt;",
    "Lcom/programmesport/adaptive/HealthMetricViewsKt;",
    "Lcom/programmesport/adaptive/HealthDataCoverageScreenKt;",
    "Lcom/programmesport/adaptive/TodayHealthSignalsKt;",
    "Lcom/programmesport/healtharchive/HealthMetricExplorer;",
    "Lcom/programmesport/healtharchive/HealthMetricAggregates;",
    "Lcom/programmesport/healtharchive/HealthCoverage;",
    "Lcom/programmesport/AssistantHealthMetricContext;",
    "Lcom/programmesport/AssistantHealthMetricAnalysis;",
    "Lcom/programmesport/adaptive/MapLibreRouteRendererKt;",
    "Lcom/programmesport/adaptive/GuardedMapResources;",
    "Lcom/programmesport/adaptive/GuardedTileRequest;",
    "Lcom/programmesport/adaptive/OutdoorLocationController;",
    "Lcom/programmesport/adaptive/OutdoorLocationControlsKt;",
    "Lcom/programmesport/OutdoorLocationFix;",
    "Lcom/programmesport/OutdoorLocationState;",
    "Lcom/programmesport/OutdoorProgress;",
    "Lorg/maplibre/android/MapLibre;",
    "Lorg/maplibre/android/maps/MapView;",
}
REQUIRED |= REQUIRED_V2
REQUIRED_EXPERIENCE_2027 = {
    "Lcom/programmesport/adaptive/Today2027Kt;",
    # Santé 2027 supersedes both old home/aggregate surfaces; require the real
    # universe, its bounded reader and its instruments, not obsolete file facades.
    "Lcom/programmesport/adaptive/Health2027Kt;",
    "Lcom/programmesport/adaptive/HealthReading2027;",
    "Lcom/programmesport/adaptive/HealthCharts2027Kt;",
    "Lcom/programmesport/adaptive/Training2027Kt;",
    "Lcom/programmesport/adaptive/Programs2027Kt;",
    "Lcom/programmesport/adaptive/AssistantScreenKt;",
    "Lcom/programmesport/adaptive/ExerciseSheet2027Kt;",
    "Lcom/programmesport/adaptive/OutdoorRoute2027Kt;",
    "Lcom/programmesport/adaptive/OutdoorMapHostKt;",
    "Lcom/programmesport/experience/assistant/AssistantCommitGate;",
}
REQUIRED |= REQUIRED_EXPERIENCE_2027
MAPLIBRE_ARM64 = "lib/arm64-v8a/libmaplibre.so"


def check_resources(apk, root=None):
    """Byte-exact resources of this checkout; no content judgement or fixed guide template."""
    root = root or Path(__file__).resolve().parent.parent
    sheets = root / "experience-2027/src/main/resources/pedagogy"
    guides = root / "exercise-visual-2027/src/main/resources/guides"
    editorial = root / "editorial-2027/src/main/resources/editorial"
    pack = json.loads((root / "content/src/main/resources/base-fr.json").read_bytes())
    ids = [e["id"] for e in pack["exercises"]]
    index = [s.strip() for s in (sheets / "index.txt").read_text().splitlines()
             if s.strip() and not s.lstrip().startswith("#")]
    if len(ids) != len(set(ids)) or len(index) != len(set(index)):
        raise ValueError("Duplicate exercise or pedagogy index ID")
    if {p.stem for p in sheets.glob("*.json")} != set(index):
        raise ValueError("Essential sheets differ from the index")
    full = sorted(guides.glob("*.json"))
    full_ids = [json.loads(p.read_bytes())["exerciseId"] for p in full]
    if len(full_ids) != len(set(full_ids)) or set(full_ids) & set(index):
        raise ValueError("Full guide duplicated or overwritten by an essential sheet")
    catalogue_only = {"swim_freestyle"}
    if catalogue_only & (set(index) | set(full_ids)):
        raise ValueError("Catalogue-only sheet has competing pedagogy")
    if set(ids) != set(index) | set(full_ids) | catalogue_only:
        raise ValueError("Pedagogy coverage differs from the real catalogue")
    for exercise in index:
        data = json.loads((sheets / (exercise + ".json")).read_bytes())
        if data["exerciseId"] != exercise or ("coached" in data and type(data["coached"]) is not bool):
            raise ValueError("Invalid exercise identity or optional coached type")
    shards = [s.strip() for s in (editorial / "shards.txt").read_text().splitlines()
              if s.strip() and not s.lstrip().startswith("#")]
    if len(shards) != len(set(shards)) or any(Path(s).name != s for s in shards):
        raise ValueError("Invalid editorial shard index")
    entries = []
    for shard in shards:
        entries += [json.loads(s) for s in (editorial / shard).read_text().splitlines()
                    if s.strip() and not s.lstrip().startswith(("//", "#"))]
    if len({e["id"] for e in entries}) != len(entries):
        raise ValueError("Duplicate editorial entry ID")
    files = [("pedagogy/index.txt", sheets / "index.txt"),
             ("base-fr.json", root / "content/src/main/resources/base-fr.json"),
             ("base-fr.sha256", root / "content/src/main/resources/base-fr.sha256")]
    files += [("pedagogy/" + s + ".json", sheets / (s + ".json")) for s in index]
    files += [("guides/" + p.name, p) for p in full]
    files += [("editorial/shards.txt", editorial / "shards.txt")]
    files += [("editorial/" + s, editorial / s) for s in shards]
    hashes = {}
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        for name, path in files:
            if names.count(name) != 1 or archive.read(name) != path.read_bytes():
                raise ValueError("Missing, duplicated or changed APK resource: " + name)
            hashes[name] = hashlib.sha256(archive.read(name)).hexdigest()
        actual = {n for n in names if n.startswith(("pedagogy/", "guides/", "editorial/")) and not n.endswith("/")}
        if actual != {n for n, _ in files if n.startswith(("pedagogy/", "guides/", "editorial/"))}:
            raise ValueError("APK contains unexpected pedagogy/guide/editorial resources")
    return {"catalogueIds": len(ids), "essentialSheets": len(index), "fullGuides": len(full),
            "coachedTrue": sum(json.loads((sheets / (s + ".json")).read_bytes()).get("coached", False) for s in index),
            "editorialEntries": len(entries), "resourceBytes": sum(p.stat().st_size for _, p in files),
            "resourcesSha256": hashes, "byteExactPackaging": True, "pedagogicalReview": False}


def class_definitions(data):
    if not data.startswith(b"dex\n"):
        raise ValueError("DEX required")
    string_count, string_offset, type_count, type_offset = struct.unpack_from("<4I", data, 56)
    class_count, class_offset = struct.unpack_from("<2I", data, 96)
    strings = []
    for i in range(string_count):
        offset, = struct.unpack_from("<I", data, string_offset + i * 4)
        # Skip the ULEB128 UTF-16 length; required descriptors contain only ASCII.
        while data[offset] & 0x80:
            offset += 1
        offset += 1
        strings.append(data[offset:data.index(b"\0", offset)].decode("utf-8", errors="replace"))
    types = [struct.unpack_from("<I", data, type_offset + i * 4)[0] for i in range(type_count)]
    return {strings[types[struct.unpack_from("<I", data, class_offset + i * 32)[0]]]
            for i in range(class_count)}


def check(apk):
    definitions = set()
    with zipfile.ZipFile(apk) as archive:
        for name in archive.namelist():
            if name.startswith("classes") and name.endswith(".dex") and "/" not in name:
                definitions.update(class_definitions(archive.read(name)))
        try:
            with archive.open(MAPLIBRE_ARM64) as library:
                header = library.read(64)
        except KeyError as error:
            raise ValueError("APK V2 incomplet : bibliothèque MapLibre arm64 absente") from error
        # A filename or another ABI is not evidence of an arm64 native library.
        # ELF64, little-endian, EM_AARCH64; no execution or GPU result is inferred.
        if (len(header) < 64 or header[:6] != b"\x7fELF\x02\x01" or
                struct.unpack_from("<H", header, 18)[0] != 183):
            raise ValueError("APK V2 incomplet : bibliothèque MapLibre arm64 invalide")
    missing = REQUIRED - definitions
    if missing:
        raise ValueError(f"APK Samsung incomplet : {sorted(missing)}")
    return {"sdkVersion": "1.1.0", "classDefinitions": sorted(REQUIRED),
            "v2ClassDefinitions": sorted(REQUIRED_V2), "nativeLibraries": [MAPLIBRE_ARM64],
            "packagingVerified": True, "galaxyReadVerified": False,
            "nativeMapPackagingVerified": True, "nativeMapRenderingVerified": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = check(args.apk)
    result["experience2027Resources"] = check_resources(args.apk)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print("APK : SDK réel, transport Samsung, classes V2 et MapLibre arm64 présents ; lecture Samsung et rendu GPU Galaxy non exécutés.")


if __name__ == "__main__":
    main()
