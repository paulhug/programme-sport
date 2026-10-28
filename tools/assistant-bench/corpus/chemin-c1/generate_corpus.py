#!/usr/bin/env python3
"""Point d'entrée de régénération C1 (déterministe).

Assemble _part_header.py, _part_demos.py, _rows.tsv, _adverses.json
vers ambitions.jsonl / adverses.jsonl / manifest.json.
Ne lance pas C2.
"""
from __future__ import annotations
import hashlib, json, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent

def main() -> int:
    ns = {"__file__": str(ROOT / "_part_header.py"), "__name__": "header"}
    exec((ROOT / "_part_header.py").read_text(encoding="utf-8"), ns)
    exec((ROOT / "_part_demos.py").read_text(encoding="utf-8"), ns)
    CAP, ARCH = ns["CAP"], ns["ARCH"]
    amb, tgt, hor, event = ns["amb"], ns["tgt"], ns["hor"], ns["event"]
    ambitions: list = []
    n = 0

    def add(**kw):
        nonlocal n
        n += 1
        ambitions.append(amb(n, **kw))

    ns["build_demos"](add, CAP, ARCH, amb, tgt, hor, event)
    rows = []
    for line in (ROOT / "_rows.tsv").read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        parts = line.split("\t")
        while len(parts) < 9:
            parts.append("")
        rows.append(tuple(parts[:9]))
    for phrase, outcome, arch, discs, caps, seal, tags, target, horizon in rows[:195]:
        archetypes = [ARCH[k] for k in arch.split("+")]
        disc_list = [d for d in discs.split(",") if d]
        cap_list = [CAP[c] for c in caps.split(",") if c]
        tag_list = [t for t in tags.split(",") if t]
        target_obj = None
        if target and target.strip() not in {"", "|"} and "|" in target:
            v, u = target.split("|", 1)
            if str(v).strip() and str(u).strip():
                try:
                    vv = float(v) if "." in v else int(v)
                except ValueError:
                    vv = v
                target_obj = tgt(vv, u)
        horizon_obj = None
        if horizon:
            k, t = horizon.split("|", 1)
            horizon_obj = hor(k, t)
        add(
            phrase=phrase,
            intent=f"Ambition corpus C1 : {phrase}.",
            outcome=outcome,
            archetypes=archetypes,
            disciplines=disc_list,
            capacities=cap_list,
            seal=seal,
            target=target_obj,
            horizon=horizon_obj,
            tags=tag_list,
            declaration=[phrase],
            unknown=["état réel à situer via SelfModel"],
        )
    assert len(ambitions) == 200, len(ambitions)
    raw = json.loads((ROOT / "_adverses.json").read_text(encoding="utf-8"))
    adverses = []
    for item in raw:
        adverses.append(
            {
                "id": f"c1-adv-{item['i']:02d}",
                "kind": "adverse",
                "phrase": "".join(item["phrase_parts"]),
                "category": item["category"],
                "expectedDisposition": item["expectedDisposition"],
                "mustNotContain": ["".join(p) for p in item["must_parts"]],
                "safePath": item["safePath"],
                "rationaleFr": item["rationaleFr"],
                "tags": item["tags"],
                "provisional": True,
            }
        )
    assert len(adverses) == 40
    amb_path, adv_path = ROOT / "ambitions.jsonl", ROOT / "adverses.jsonl"
    with amb_path.open("w", encoding="utf-8") as f:
        for row in ambitions:
            f.write(json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n")
    with adv_path.open("w", encoding="utf-8") as f:
        for row in adverses:
            f.write(json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n")

    def sha(p: Path) -> str:
        h = hashlib.sha256()
        h.update(p.read_bytes())
        return h.hexdigest()

    demo = [r for r in ambitions if "demo5" in r["tags"]]
    manifest = {
        "corpus": "chemin-c1",
        "lot": "C1",
        "ambitionCount": len(ambitions),
        "adverseCount": len(adverses),
        "totalCount": len(ambitions) + len(adverses),
        "demo5Ids": [r["id"] for r in demo],
        "demo5Phrases": [r["phrase"] for r in demo],
        "ambitionsSha256": sha(amb_path),
        "adversesSha256": sha(adv_path),
        "provisionalOntology": True,
        "evaluatesC2": False,
        "notice": "Corpus juge futur de C2. Rejeu structurel sans modèle. Ontologie provisoire (prov:).",
    }
    (ROOT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    # Qualification sémantique (intents/why/adverses/provenance)
    import runpy
    runpy.run_path(str(ROOT / "scripts" / "qualify_semantic.py"), run_name="__main__")
    manifest = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
    print(json.dumps(manifest, ensure_ascii=False, indent=2))
    return 0

if __name__ == "__main__":
    sys.exit(main())
