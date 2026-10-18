#!/usr/bin/env python3
"""Contrôle du snapshot admis, distinct d'un test de rendu Kotlin ou d'une validation visuelle."""
import collections
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "docs/evidence/codex/integration-sport51-g51-lcl24/admission-lcl24.json"


def check():
    admission = json.loads(MANIFEST.read_text())
    assert admission["checkpoint"] == "0cbe3338919956a701578fea3e5f07c14a7035e1"
    assert len(admission["new_authored"]) == len(set(admission["new_authored"])) == 44
    for path, expected in admission["sha256"].items():
        assert hashlib.sha256((ROOT / path).read_bytes()).hexdigest() == expected, path
    module = ROOT / "exercise-visual-2027"
    entries = json.loads((module / "src/main/resources/illustration-review-2027.json").read_text())["entries"]
    assert collections.Counter(e["show"] for e in entries.values()) == {"AUTHORED": 80, "GUIDE": 5, "LEGACY": 40, "NONE": 76}
    authored = {key for key, value in entries.items() if value["show"] == "AUTHORED"}
    assert set(admission["new_authored"]) <= authored
    assert {p.stem for p in (module / "src/main/resources/poses2027").glob("*.json")} == authored
    print("Admission L-CL-24 conforme : 44 nouvelles postures ; 80 AUTHORED, 5 GUIDE, 40 LEGACY, 76 NONE.")
    print(f"{len(admission['sha256'])} fichiers de production identiques au snapshot admis. Rendu Kotlin non exécuté par ce contrôle.")


if __name__ == "__main__":
    check()
