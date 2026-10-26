#!/usr/bin/env python3
"""One-off Windows checkout repair for SHA-linked exercise illustrations.

Reads only exact tracked Git objects, writes only CRLF-distorted public JSON
resources after verifying the entire set, saves originals outside the repo.
Never connects to Android/ADB, changes signatures, rewrites hashes or drops data.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile

PREFIX = "exercise-visual-2027/src/main/resources/"
REGISTRY = PREFIX + "illustration-review-2027.json"
CHAIN = [
    "illustration-admissions-lcl25.json",
    "illustration-admissions-lcl30.json",
    "illustration-admissions-lcl31.json",
    "illustration-admissions-lcl32.json",
    "illustration-admissions-lcl33.json",
    "illustration-admissions-lcl34.json",
    "illustration-admissions-lcl36.json",
    "illustration-guide-admissions-lcl37.json",
]


def git(root: Path, *args: str, binary: bool = False):
    result = subprocess.run(["git", *args], cwd=root, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, check=False)
    if result.returncode:
        raise ValueError("Git command refused: " + args[0])
    return result.stdout if binary else result.stdout.decode("utf-8", errors="replace").strip()


def canonical_resources(root: Path) -> dict[str, bytes]:
    archive = git(root, "archive", "--format=tar", "HEAD",
                  PREFIX.rstrip("/"), binary=True)
    found: dict[str, bytes] = {}
    with tarfile.open(fileobj=io.BytesIO(archive), mode="r:") as tar:
        for item in tar:
            if not item.isfile() or not item.name.startswith(PREFIX) or not item.name.endswith(".json"):
                continue
            if item.name in found:
                raise ValueError("Duplicate Git archive entry")
            stream = tar.extractfile(item)
            if stream is None:
                raise ValueError("Unreadable Git archive member")
            found[item.name] = stream.read()
    if REGISTRY not in found or any(PREFIX + name not in found for name in CHAIN):
        raise ValueError("Required Git visual admission resources missing")
    return found


def check_chain(data: dict[str, bytes]) -> None:
    previous = data[REGISTRY]
    for name in CHAIN:
        raw = data[PREFIX + name]
        expected = json.loads(raw.decode("utf-8"))["historicalRegisterSha256"]
        actual = hashlib.sha256(previous).hexdigest()
        if expected != actual:
            raise ValueError("Git visual admission link differs: " + name)
        previous = raw


def execute(root: Path, repair: bool) -> None:
    if git(root, "branch", "--show-current") != "codex/android-shared-lab-20261025":
        raise ValueError("Unexpected branch")
    if git(root, "diff", "--cached", "--name-only"):
        raise ValueError("Staged modifications present: preserve them before repair")

    originals = canonical_resources(root)
    check_chain(originals)
    deviations: dict[str, bytes] = {}
    for path, expected in originals.items():
        file = root / path
        if not file.is_file():
            raise ValueError("Missing tracked resource: " + path)
        current = file.read_bytes()
        if current == expected:
            continue
        if current.replace(b"\r\n", b"\n") != expected:
            raise ValueError("Non-CRLF alteration: " + path)
        deviations[path] = current

    print("Visual JSON resources verified:", len(originals))
    print("Windows CRLF-only variants:", len(deviations))
    if not repair:
        print("Read-only check; no files modified.")
        return

    if deviations:
        local = os.environ.get("LOCALAPPDATA")
        if not local:
            raise ValueError("LOCALAPPDATA missing; backup directory unknown")
        stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
        backup = Path(local) / "ProgrammeSportLab" / "backups" / f"visual-lf-{stamp}-{os.getpid()}"
        for name, current in deviations.items():
            destination = backup / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            with destination.open("xb") as writer:
                writer.write(current)
        print("Original CRLF files backed up outside repository:", backup)

        # The preflight above already checked every file before writing any.
        for name in sorted(deviations):
            destination = root / name
            with tempfile.NamedTemporaryFile(dir=destination.parent,
                                             prefix=".visual-lf-", delete=False) as writer:
                writer.write(originals[name])
                temp = Path(writer.name)
            os.replace(temp, destination)

        # Stage only these proven tracked resources. All staged hashes must equal
        # the HEAD tree: no actual commit, content or approval change permitted.
        for i in range(0, len(deviations), 40):
            git(root, "-c", "core.autocrlf=false", "add", "--",
                *sorted(deviations)[i:i+40])
        if git(root, "diff", "--cached", "--name-only"):
            raise ValueError("Index would differ from HEAD; stop and inspect")

    refreshed = canonical_resources(root)
    for name, expected in refreshed.items():
        if (root / name).read_bytes() != expected:
            raise ValueError("Not byte-exact after repair: " + name)
    check_chain({name: (root / name).read_bytes() for name in refreshed})
    remaining = git(root, "status", "--porcelain")
    if remaining:
        raise ValueError("Working tree not clean after repair; preserve files and inspect git status")
    print("VISUAL RESOURCE CHAIN AND GIT: VERIFIED")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path.cwd())
    parser.add_argument("--repair", action="store_true",
                        help="Restore only byte-equivalent CRLF resources, after backing up originals")
    args = parser.parse_args()
    try:
        execute(args.repo.resolve(), args.repair)
    except (OSError, ValueError, KeyError, json.JSONDecodeError, tarfile.TarError) as error:
        print("LAB_VISUAL_FAILED:", str(error), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
