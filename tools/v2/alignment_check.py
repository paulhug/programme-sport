#!/usr/bin/env python3
"""Lecture SEULE de la branche Work : qu'est-ce qui a changé dans la surface de contrat Claude ?

Protocole de docs/CLAUDE-PARALLEL-V2.md : avant chaque lot, comparer le HEAD Work courant au
dernier HEAD observé (journal de docs/contracts/CLAUDE-WORK-ALIGNMENT.md) et ne lire que les
fichiers qui fixent les dimensions des sous-systèmes Claude. Le script n'écrit rien dans Git, ne
change pas de branche et ne contacte pas le réseau (il suppose un `git fetch origin` préalable).

    python3 tools/v2/alignment_check.py                      # depuis le dernier HEAD du journal
    python3 tools/v2/alignment_check.py --since <sha> --work origin/chatgpt/samsung-health-android-043
    python3 tools/v2/alignment_check.py --json
"""
from __future__ import annotations

import argparse
import fnmatch
import json
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
REGISTER = ROOT / "docs/contracts/CLAUDE-WORK-ALIGNMENT.md"
WORK_REF = "origin/chatgpt/samsung-health-android-043"

# Fichier (motif) → sous-systèmes Claude dont il fixe une dimension. Tenu en phase avec le tableau
# « Surface de contrat surveillée » du registre (vérifié par test_alignment_check.py).
SURFACE = {
    "domain-model/src/main/kotlin/com/programmesport/BodyLocation.kt": "A",
    "domain-model/src/main/kotlin/com/programmesport/Model.kt": "A B",
    "content/src/main/resources/base-fr.json": "A B",
    "engine-core/src/main/kotlin/com/programmesport/PainPhrases.kt": "A",
    "engine-core/src/main/kotlin/com/programmesport/PainTriage.kt": "A",
    "engine-core/src/main/kotlin/com/programmesport/AnatomicalLoad.kt": "A",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/BodyMap.kt": "A",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/*Sketch*.kt": "B",
    "domain-model/src/main/kotlin/com/programmesport/Routes.kt": "C",
    "domain-model/src/main/kotlin/com/programmesport/OfflineMaps.kt": "C",
    "engine-core/src/main/kotlin/com/programmesport/RouteMath.kt": "C",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt": "C",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineMapDrawing.kt": "C",
    "connectors/src/main/kotlin/com/programmesport/MapNetworkPolicy.kt": "C",
    "app-ui/src/main/AndroidManifest.xml": "C",
    "settings.gradle.kts": "intégration",
    "gradle/verification-metadata.xml": "intégration",
    "*/gradle.lockfile": "intégration",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/DesignSystem.kt": "A B C D",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/DesignTokens.kt": "A B C D",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Destinations*.kt": "D",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt": "C",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt": "B D",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/SignatureV2.kt": "D",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt": "D",
    "domain-model/src/main/kotlin/com/programmesport/OutdoorLocation.kt": "F",
    "engine-core/src/main/kotlin/com/programmesport/OutdoorProgress.kt": "F",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocation*.kt": "F",
    "engine-core/src/main/kotlin/com/programmesport/GpxImport.kt": "G",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/CatalogueSketches.kt": "B H",
}


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True)


def last_observed(register: pathlib.Path = REGISTER) -> str | None:
    """Dernier SHA complet du journal des observations (dernière ligne qui en contient un)."""
    shas = re.findall(r"\|\s*[^|]*\|\s*`([0-9a-f]{40})`", register.read_text(encoding="utf-8"))
    return shas[-1] if shas else None


def classify(paths: list[str]) -> dict[str, list[str]]:
    hits: dict[str, list[str]] = {}
    for path in paths:
        for pattern, systems in SURFACE.items():
            if fnmatch.fnmatch(path, pattern):
                hits.setdefault(path, []).extend(systems.split())
    return {p: sorted(set(s)) for p, s in hits.items()}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--since", help="dernier HEAD Work observé (défaut : journal du registre)")
    parser.add_argument("--work", default=WORK_REF)
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    since = args.since or last_observed()
    head = git("rev-parse", args.work).strip()
    if not since:
        print("Aucun HEAD observé dans le registre : renseigner --since")
        return 2
    changed = [line for line in git("diff", "--name-only", f"{since}..{head}").splitlines() if line]
    commits = [line for line in git("log", "--format=%h %s", f"{since}..{head}").splitlines() if line]
    relevant = classify(changed)
    report = {"since": since, "work_head": head, "commits": commits, "changed_files": len(changed), "contract_surface": relevant}
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        print(f"HEAD Work : {head}\nDepuis    : {since}\nCommits   : {len(commits)} ; fichiers modifiés : {len(changed)}")
        for c in commits[:30]:
            print(f"  {c}")
        if relevant:
            print("Surface de contrat touchée :")
            for path, systems in sorted(relevant.items()):
                print(f"  [{' '.join(systems)}] {path}")
        else:
            print("Aucun fichier de la surface de contrat Claude n'a changé.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
