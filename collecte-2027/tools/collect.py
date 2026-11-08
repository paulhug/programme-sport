#!/usr/bin/env python3
"""Point d'entrée de la collecte éditoriale (Expérience 2027).

    python3 tools/collect.py verify    --entries data/lots/*.app.jsonl
    python3 tools/collect.py sources   --candidates data/lots/*.candidates.jsonl
    python3 tools/collect.py dedup     --spec data/dedup-spec.json --index data/dedup-index.json
    python3 tools/collect.py dedup-check --index data/dedup-index.json --candidates data/candidates.jsonl
    python3 tools/collect.py lots      --candidates ... --report ... --out-dir ...
    python3 tools/collect.py stats     --index data/dedup-index.json

Chaque sous-commande appelle l'outil dédié du même dossier ; `verify` reproduit
exactement les règles de `EditorialCorpus.validate()` du module `editorial-2027`
de l'application.
"""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent


def run(script: str, argv: list[str]) -> int:
    cmd = [sys.executable, str(HERE / script)] + argv
    return subprocess.call(cmd)


def main(argv: list[str]) -> int:
    if not argv:
        print(__doc__)
        return 2
    cmd, rest = argv[0], argv[1:]
    if cmd == "verify":
        return run("validate_entries.py", ["--entries", *rest])
    if cmd == "sources":
        return run("verify_sources.py", rest)
    if cmd == "dedup":
        return run("dedup.py", ["build", *rest])
    if cmd == "dedup-check":
        return run("dedup.py", ["check", *rest])
    if cmd == "lots":
        return run("make_lots.py", rest)
    if cmd == "stats":
        return run("dedup.py", ["stats", *rest])
    if cmd == "test":
        return run("test_dedup.py", rest)
    print("commande inconnue :", cmd, file=sys.stderr)
    print(__doc__)
    return 2


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
