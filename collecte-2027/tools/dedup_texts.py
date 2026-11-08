#!/usr/bin/env python3
"""Retire les entrées dont le texte est déjà présent dans un lot antérieur.

Cas réel : une chronique du XVe siècle citée par Champagnac dans son *Chronique du
crime* et parue dans l'édition originale de Froissart — même phrase, deux fiches.
Ce n'est pas une nouveauté : une seule entrée est conservée, la plus ancienne.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main() -> None:
    lots = sorted((ROOT / "data" / "lots").glob("lot-*.app.jsonl"))
    seen: set[str] = set()
    removed = 0
    for lot in lots:
        kept = []
        for line in lot.read_text(encoding="utf-8").splitlines():
            if not line.strip():
                continue
            e = json.loads(line)
            t = e["t"].strip()
            if t in seen:
                removed += 1
                continue
            seen.add(t)
            kept.append(line)
        if removed:
            lot.write_text("\n".join(kept) + "\n", encoding="utf-8")
    # on recompte les manifestes
    for mf in ("data/lots/manifest.json", "data/lots/manifest-c2.json"):
        p = ROOT / mf
        if not p.exists():
            continue
        m = json.loads(p.read_text(encoding="utf-8"))
        for lot in m["lots"]:
            f = ROOT / lot["app_file"]
            if f.exists():
                lot["count"] = len([x for x in f.read_text(encoding="utf-8").splitlines() if x.strip()])
        m["total"] = sum(l["count"] for l in m["lots"])
        p.write_text(json.dumps(m, ensure_ascii=False, indent=1), encoding="utf-8")
    print("entrées retirées (texte déjà publié) :", removed)


if __name__ == "__main__":
    main()
