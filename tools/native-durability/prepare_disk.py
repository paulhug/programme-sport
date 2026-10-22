#!/usr/bin/env python3
"""Reclaim only this disposable CI run's Gradle caches and generated intermediates."""
import argparse
import json
import os
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[2]
MODULES = ("domain-model", "engine-core", "content", "data-local", "connectors", "app-ui",
           "anatomy-v2", "exercise-media-v2", "map-v2", "navigation-v2", "route-export-v2",
           "media-factory-v2", "exercise-visual-2027", "route-safety-v2", "editorial-2027", "experience-2027")
MINIMUM_FREE = 8 * 1024**3

def reclaim(root, gradle_home, minimum=MINIMUM_FREE):
    root, gradle_home = Path(root), Path(gradle_home)
    before = shutil.disk_usage(root).free
    removed = []
    targets = [gradle_home / "caches"]
    for module in MODULES:
        # Keep outputs/APKs and reports. No source, persisted app data, SDK, keys or home deletion.
        targets.extend(root / module / "build" / name for name in
                       ("intermediates", "tmp", "kotlin", "generated", "classes", "test-results", "test-snapshots"))
    for target in targets:
        owner=gradle_home if target == gradle_home / "caches" else root
        chain=[target,*target.parents]
        for ancestor in chain[:chain.index(owner)+1]:
            if ancestor.is_symlink():
                raise ValueError("Refusing symlink cleanup target or parent")
    for target in targets:
        if target.is_dir():
            shutil.rmtree(target)
            removed.append("gradle-caches" if target == gradle_home / "caches" else str(target.relative_to(root)))
    after = shutil.disk_usage(root).free
    return dict(runtime="Disposable GitHub runner host storage only; not Android validation",
                freeBeforeBytes=before, freeAfterBytes=after, requiredFreeBytes=minimum,
                ready=after >= minimum, removed=removed)

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--gradle-home", type=Path, required=True)
    p.add_argument("--output", type=Path, required=True)
    a = p.parse_args()
    if os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted":
        raise RuntimeError("Cleanup is restricted to a disposable GitHub-hosted runner")
    if a.gradle_home.resolve() != Path(os.environ["GRADLE_USER_HOME"]).resolve():
        raise RuntimeError("Unexpected Gradle cache owner")
    report = reclaim(ROOT, a.gradle_home)
    a.output.parent.mkdir(parents=True, exist_ok=True)
    a.output.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report))
    if not report["ready"]:
        raise RuntimeError("Insufficient disk after bounded cleanup; no emulator retry")

if __name__ == "__main__":
    main()
