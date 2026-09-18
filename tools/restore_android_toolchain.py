#!/usr/bin/env python3
"""Restore pinned Linux x64 build tools, independently of a previous workspace.

No signing key is downloaded or generated. Existing installations are never
overwritten. SDK descriptors preserve the official types/revisions/licenses.
"""
import argparse
import copy
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import xml.etree.ElementTree as ET
import zipfile

PINS = [
    ("gradle-9.6.0-bin.zip", "https://downloads.gradle.org/distributions/gradle-9.6.0-bin.zip", "sha256", "bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01", "gradle-9.6.0", None),
    ("java17.tar.gz", "https://corretto.aws/downloads/resources/17.0.20.10.1/amazon-corretto-17.0.20.10.1-linux-x64.tar.gz", "sha256", "74ff458657da91ca222681993e3c6b9a8e3629ca8e61c0d8cd90527280da9aa5", "java17", None),
    ("java21.tar.gz", "https://corretto.aws/downloads/resources/21.0.12.9.1/amazon-corretto-21.0.12.9.1-linux-x64.tar.gz", "sha256", "f79824540cef882da0cdf1369f9d1d69afc14b5a9bc3a771fd5bb795793ce2f2", "java21", None),
    ("platform-37.0_r02.zip", "https://dl.google.com/android/repository/platform-37.0_r02.zip", "sha1", "ed8ebf7f8822a4de5686d427f237d2fa30ff7410", "android-sdk/platforms/android-37.0", "platforms;android-37.0"),
    ("build-tools_r36_linux.zip", "https://dl.google.com/android/repository/build-tools_r36_linux.zip", "sha1", "b0b6376977657e8ad9b969bacf4093601da2c6fb", "android-sdk/build-tools/36.0.0", "build-tools;36.0.0"),
    ("platform-tools_r37.0.1-linux.zip", "https://dl.google.com/android/repository/platform-tools_r37.0.1-linux.zip", "sha1", "477254aa5f903c15cf51001717bdf347fb6b53e0", "android-sdk/platform-tools", "platform-tools"),
]


def download(url, path):
    partial = path.with_suffix(path.suffix + ".partial")
    subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error",
                    "--connect-timeout", "30", "--max-time", "600", "--retry", "2",
                    "--output", str(partial), url], check=True)
    partial.replace(path)


def verify(path, algorithm, expected):
    with path.open("rb") as source:
        actual = hashlib.file_digest(source, algorithm).hexdigest()
    if actual != expected:
        raise ValueError(f"Checksum mismatch: {path.name}; preserved for diagnosis")


def extract(archive, destination):
    if archive.name.endswith(".zip"):
        with zipfile.ZipFile(archive) as zipped:
            for entry in zipped.infolist():
                path = (destination / entry.filename).resolve()
                if not path.is_relative_to(destination.resolve()) or (entry.external_attr >> 16) & 0o170000 == 0o120000:
                    raise ValueError("Unsafe archive path")
            zipped.extractall(destination)
            for entry in zipped.infolist():
                if not entry.is_dir() and (entry.external_attr >> 16) & 0o111:
                    (destination / entry.filename).chmod(0o755)
    else:
        with tarfile.open(archive) as tar:
            tar.extractall(destination, filter="data")
    children = list(destination.iterdir())
    if len(children) != 1 or not children[0].is_dir():
        raise ValueError("Expected one tool directory")
    return children[0]


def sdk_descriptor(repository, package_id, destination):
    remote = next(n for n in repository.findall("remotePackage") if n.get("path") == package_id)
    local = ET.Element("localPackage", {"path": package_id, "obsolete": "false"})
    for child in remote:
        if child.tag not in {"archives", "channelRef"}:
            local.append(copy.deepcopy(child))
    root = ET.Element("{http://schemas.android.com/repository/android/common/02}repository", {
        "xmlns:sdk": "http://schemas.android.com/sdk/android/repo/repository2/03",
        "xmlns:generic": "http://schemas.android.com/repository/android/generic/02",
    })
    for license in repository.findall("license"):
        root.append(copy.deepcopy(license))
    root.append(local)
    ET.ElementTree(root).write(destination / "package.xml", encoding="utf-8", xml_declaration=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--archives", type=Path, required=True)
    parser.add_argument("--destination", type=Path, required=True)
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    args.archives.mkdir(parents=True, exist_ok=True)
    args.destination.mkdir(parents=True, exist_ok=True)
    repo = args.archives / "android-repository-v3.xml"
    if not repo.exists() and not args.offline:
        download("https://dl.google.com/android/repository/repository2-3.xml", repo)
    repository = ET.parse(repo).getroot()
    evidence = []
    for name, url, algo, checksum, relative, package in PINS:
        archive = args.archives / name
        if not archive.exists() and not args.offline:
            download(url, archive)
        verify(archive, algo, checksum)
        destination = args.destination / relative
        if destination.exists():
            raise SystemExit(f"Refusing to overwrite {destination}; use a fresh destination")
        with tempfile.TemporaryDirectory(prefix="tool-extract-", dir=args.destination) as temp:
            extracted = extract(archive, Path(temp))
            if package:
                sdk_descriptor(repository, package, extracted)
            destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(extracted), destination)
        evidence.append(dict(file=name, url=url, algorithm=algo, checksum=checksum))
        print(f"Restored and verified: {relative}", flush=True)
    (args.destination / "restoration.json").write_text(json.dumps(evidence, indent=2) + "\n")
    print("Toolchain restored. Configure JAVA_HOME, SPORT_TEST_JAVA_HOME, ANDROID_HOME and SPORT_GRADLE_BIN.")


if __name__ == "__main__":
    main()
