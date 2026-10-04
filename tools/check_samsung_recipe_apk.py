#!/usr/bin/env python3
"""Check actual class definitions in the unminified Preview DEX, not string mentions.

This is a packaging check, not proof of Galaxy permission or successful Samsung reads.
"""
import argparse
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
    "Lcom/programmesport/adaptive/HealthHomeScreenKt;",
    "Lcom/programmesport/adaptive/ProgressHomeScreenKt;",
    "Lcom/programmesport/adaptive/ProductComponentsKt;",
    "Lcom/programmesport/adaptive/ProductActivityVisualsKt;",
    "Lcom/programmesport/adaptive/AssistantContextPickerKt;",
    "Lcom/programmesport/healtharchive/HealthDashboard;",
    "Lcom/programmesport/ChartSampling;",
    "Lcom/programmesport/RouteSegments;",
    "Lcom/programmesport/AssistantSelectedContext;",
    "Lcom/programmesport/AssistantContextSelection;",
}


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
    missing = REQUIRED - definitions
    if missing:
        raise ValueError(f"APK Samsung incomplet : {sorted(missing)}")
    return {"sdkVersion": "1.1.0", "classDefinitions": sorted(REQUIRED),
            "packagingVerified": True, "galaxyReadVerified": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = check(args.apk)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print("APK : SDK réel, transport et session Samsung présents ; recette Galaxy non exécutée.")


if __name__ == "__main__":
    main()
