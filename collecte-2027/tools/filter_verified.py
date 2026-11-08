#!/usr/bin/env python3
"""Ne publie que les citations prouvées.

Une citation dont le texte n'a pas pu être retrouvé dans son fichier source ne peut
pas être présentée comme sourcée : elle est retirée du lot (et comptée comme non
vérifiée dans le rapport de passation).
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--lots-dir", default="data/lots")
    ap.add_argument("--manifest", default="data/lots/manifest.json")
    args = ap.parse_args()

    lots_dir = Path(args.lots_dir)
    manifest = json.loads(Path(args.manifest).read_text(encoding="utf-8"))
    removed_total = 0
    for lot in manifest["lots"]:
        proofs_path = lots_dir / (Path(lot["candidates_file"]).stem.replace(".candidates", "") + ".proofs.jsonl")
        if not proofs_path.exists():
            continue
        proofs = {json.loads(l)["id"]: json.loads(l) for l in proofs_path.read_text(encoding="utf-8").splitlines() if l.strip()}
        bad = {pid for pid, p in proofs.items() if p.get("verification") != "opened_text_match"}
        if not bad:
            continue
        for suffix in (".app.jsonl", ".candidates.jsonl"):
            f = lots_dir / (Path(lot["candidates_file"]).stem.replace(".candidates", "") + suffix)
            if not f.exists():
                continue
            kept = []
            for line in f.read_text(encoding="utf-8").splitlines():
                if not line.strip():
                    continue
                r = json.loads(line)
                if r["id"] in bad:
                    continue
                kept.append(line)
            f.write_text("\n".join(kept) + "\n", encoding="utf-8")
        removed = len(bad)
        removed_total += removed
        lot["count"] -= removed
        lot["unverified_removed"] = removed
        print("%s : %d citation(s) retirée(s) (texte non retrouvé dans la source)" % (lot["lot"], removed))
    manifest["total"] = sum(l["count"] for l in manifest["lots"])
    Path(args.manifest).write_text(json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
    print("total publié après contrôle :", manifest["total"], "(retirées :", removed_total, ")")


if __name__ == "__main__":
    main()
