#!/usr/bin/env python3
"""Offline check of official Samsung inputs and generated Debug flags. Never checks authorization."""
import argparse
import io
from pathlib import Path
import re
import zipfile

from prepare_samsung_ci_sdk import validate_aar

REQUIRED = {
    "com/samsung/android/sdk/health/data/HealthDataService.class",
    "com/samsung/android/sdk/health/data/HealthDataStore.class",
    "com/samsung/android/sdk/health/data/request/DataTypes.class",
}


def check_aar(path):
    data = Path(path).read_bytes()
    validate_aar(data)
    with zipfile.ZipFile(io.BytesIO(data)) as aar:
        with zipfile.ZipFile(io.BytesIO(aar.read("classes.jar"))) as classes:
            missing = REQUIRED - set(classes.namelist())
            if missing:
                raise ValueError("Samsung classes missing: " + ", ".join(sorted(missing)))


def check_build_config(path):
    source = Path(path).read_text(encoding="utf-8")
    for name in ("SAMSUNG_HEALTH_SDK", "PRIVATE_RECIPE", "DEBUG"):
        if not re.search(r"public\s+static\s+final\s+boolean\s+" + name + r"\s*=\s*(?:Boolean\.parseBoolean\(\"true\"\)|true)\s*;", source):
            raise ValueError("Generated Debug BuildConfig must enable " + name)
    if not re.search(r'APPLICATION_ID\s*=\s*"com\.programmesport\.adaptive\.debug"\s*;', source):
        raise ValueError("Generated BuildConfig is not the private Debug application")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aar", required=True, type=Path)
    parser.add_argument("--build-config", type=Path)
    args = parser.parse_args()
    check_aar(args.aar)
    if args.build_config:
        check_build_config(args.build_config)
    print("Official Samsung 1.1.0 AAR and required classes verified." +
          (" Generated Debug Samsung/private flags verified." if args.build_config else ""))
    print("Samsung certificate authorization and Galaxy reads remain unverified.")


if __name__ == "__main__":
    main()
