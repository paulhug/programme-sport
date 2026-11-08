#!/usr/bin/env python3
"""Reconstitue `sources/manifest.json` à partir des parties JSONL publiées."""
from __future__ import annotations

import json
import sys
from pathlib import Path


def main() -> None:
    root = Path(sys.argv[1] if len(sys.argv) > 1 else "sources")
    parts = sorted(root.glob("manifest-*.jsonl"))
    if not parts:
        print("aucune partie trouvée dans", root)
        return
    sources = []
    for p in parts:
        for line in p.read_text(encoding="utf-8").splitlines():
            if line.strip():
                sources.append(json.loads(line))
    out = root / "manifest.json"
    out.write_text(json.dumps({
        "generated_at": None, "count": len(sources), "sources": sources,
        "note": ("Reconstitué par tools/merge_manifest.py depuis les parties JSONL."),
    }, ensure_ascii=False, indent=1), encoding="utf-8")
    print("manifest.json :", len(sources), "sources")


if __name__ == "__main__":
    main()
