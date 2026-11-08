#!/usr/bin/env python3
"""Sélection des entrées admises et découpe en lots publiables.

Seules les décisions NEW du dédoublonnage global entrent dans le compteur de nouveautés.
Un plafond par auteur et par œuvre évite la concentration : la réserve doit être large,
internationale et variée, pas l'archivage d'un seul auteur.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--candidates", required=True)
    ap.add_argument("--report", required=True)
    ap.add_argument("--out-dir", default=str(ROOT / "data" / "lots"))
    ap.add_argument("--manifest", default=str(ROOT / "data" / "lots" / "manifest.json"))
    ap.add_argument("--lot-size", type=int, default=500)
    ap.add_argument("--per-author", type=int, default=45)
    ap.add_argument("--per-work", type=int, default=18)
    ap.add_argument("--first-lot", type=int, default=1)
    ap.add_argument("--max-lots", type=int, default=0)
    ap.add_argument("--already", nargs="*", default=[], help="lots déjà publiés (leurs identifiants sont exclus)")
    args = ap.parse_args()

    cands = {}
    for line in Path(args.candidates).read_text(encoding="utf-8").splitlines():
        if line.strip():
            r = json.loads(line)
            cands[r["id"]] = r
    report = [json.loads(l) for l in Path(args.report).read_text(encoding="utf-8").splitlines() if l.strip()]

    admitted = [cands[r["candidate_id"]] for r in report
                if r["verdict"] == "NEW" and r["candidate_id"] in cands]
    admitted.sort(key=lambda r: (-r["_p"].get("score", 0), r["id"]))

    def suffix_of(ident: str) -> str:
        """Identifiant = lot-<auteur>-<empreinte> : l'empreinte est stable quel que soit le lot."""
        parts = ident.split("-")
        return "-".join(parts[2:]) if len(parts) > 2 else ident

    taken: set[str] = set()
    for f in args.already:
        p = Path(f)
        if p.exists():
            for line in p.read_text(encoding="utf-8").splitlines():
                if line.strip():
                    taken.add(suffix_of(json.loads(line)["id"]))
    if taken:
        before = len(admitted)
        admitted = [r for r in admitted if suffix_of(r["id"]) not in taken]
        print("exclus (déjà publiés) :", before - len(admitted))

    per_author: dict[str, int] = {}
    per_work: dict[str, int] = {}
    selected = []
    for r in admitted:
        a = r["_p"].get("source_author") or "?"
        w = r["_p"].get("source_title") or "?"
        if per_author.get(a, 0) >= args.per_author:
            continue
        if per_work.get(w, 0) >= args.per_work:
            continue
        per_author[a] = per_author.get(a, 0) + 1
        per_work[w] = per_work.get(w, 0) + 1
        selected.append(r)

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    lots = []
    used_ids: set[str] = set()
    size = args.lot_size
    for i in range(0, len(selected), size):
        chunk = selected[i:i + size]
        num = args.first_lot + i // size
        if args.max_lots and len(lots) >= args.max_lots:
            break
        app_path = out_dir / ("lot-%03d.app.jsonl" % num)
        cand_path = out_dir / ("lot-%03d.candidates.jsonl" % num)
        with app_path.open("w", encoding="utf-8") as ah, cand_path.open("w", encoding="utf-8") as ch:
            for r in chunk:
                rec = dict(r)
                prov = rec.pop("_p")
                prov["lot"] = "lot-%03d" % num
                # l'identifiant garde l'empreinte du contenu : il est unique dans tout le dépôt
                suffix = rec["id"].split("-", 2)[-1]
                rec["id"] = "lot%03d-%s" % (num, suffix)
                if rec["id"] in used_ids:
                    continue
                used_ids.add(rec["id"])
                ah.write(json.dumps(rec, ensure_ascii=False) + "\n")
                full = dict(rec)
                full["_p"] = prov
                ch.write(json.dumps(full, ensure_ascii=False) + "\n")
        lots.append({
            "lot": "lot-%03d" % num,
            "count": len(chunk),
            "app_file": "data/lots/%s" % app_path.name,
            "candidates_file": "data/lots/%s" % cand_path.name,
            "authors": sorted({r["_p"].get("source_author") for r in chunk if r["_p"].get("source_author")}),
            "works": len({r["_p"].get("source_title") for r in chunk}),
        })
        print("lot-%03d : %d entrées, %d auteurs, %d œuvres"
              % (num, len(chunk), len(lots[-1]["authors"]), lots[-1]["works"]))

    manifest = {
        "collector": "minimax",
        "branch": "minimax/editorial-citations-5000-20261108",
        "lots": lots,
        "total": sum(l["count"] for l in lots),
        "caps": {"per_author": args.per_author, "per_work": args.per_work, "lot_size": size},
        "rejected": {
            "DUPLICATE": sum(1 for r in report if r["verdict"] == "DUPLICATE"),
            "REVIEW_REQUIRED": sum(1 for r in report if r["verdict"] == "REVIEW_REQUIRED"),
            "DOCUMENTARY_IMPROVEMENT": sum(1 for r in report if r["verdict"] == "DOCUMENTARY_IMPROVEMENT"),
            "not_selected_by_caps": len(admitted) - sum(l["count"] for l in lots),
        },
    }
    Path(args.manifest).write_text(json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
    print("total publié dans les lots :", manifest["total"])


if __name__ == "__main__":
    main()
