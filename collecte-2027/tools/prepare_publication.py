#!/usr/bin/env python3
"""Prépare l'ensemble à publier (copie filtrée + découpe de l'index global)."""
from __future__ import annotations

import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PUB = Path("/workspace/publish/collecte-2027")


def main() -> None:
    if PUB.exists():
        shutil.rmtree(PUB)
    for sub in ("docs", "tools", "data/lots", "data/dedup-index", "sources", "reports"):
        (PUB / sub).mkdir(parents=True, exist_ok=True)

    # --- outils et documents
    for f in sorted((ROOT / "tools").glob("*.py")):
        shutil.copy2(f, PUB / "tools" / f.name)
    for f in sorted((ROOT / "tools").glob("*.sh")):
        shutil.copy2(f, PUB / "tools" / f.name)
    for name in ("README.md", "HANDOFF-MINIMAX-20261108.md"):
        src = ROOT / name
        if src.exists():
            shutil.copy2(src, PUB / name)
    shutil.copy2(ROOT / "docs" / "INPUT-FORMAT.md", PUB / "docs" / "INPUT-FORMAT.md")

    # --- index officiel
    shutil.copy2(ROOT / "reference" / "official-index.json", PUB / "data" / "official-index.json")
    shutil.copy2(ROOT / "data" / "official-index.jsonl", PUB / "data" / "official-index.jsonl")

    # --- index global : l'index officiel d'un côté, les entrées admises de l'autre
    index = json.loads((ROOT / "data" / "dedup-index.json").read_text(encoding="utf-8"))
    official = [e for e in index["entries"] if e["corpus"] == "official-index"]
    admitted = [e for e in index["entries"] if e["corpus"] != "official-index"]
    base = {
        "version": index["version"],
        "source": "official-index + entrées admises par le collecteur MiniMax",
        "note": ("Index unifié de dédoublonnage. Les entrées « official-index » proviennent "
                 "du corpus déjà intégré à l'application ; les autres sont les citations "
                 "admises par la collecte MiniMax. Recharger avec tools/dedup.py build."),
        "counts": index.get("counts", {}),
    }
    (PUB / "data" / "dedup-index.json").write_text(
        json.dumps({**base, "entries": official}, ensure_ascii=False, indent=1), encoding="utf-8")
    # Les entrées admises sont publiées sans leur texte : celui-ci vit dans les lots, et le
    # descripteur de reconstruction (data/dedup-spec.json) sait les recharger.
    chunk = 1200
    for i in range(0, len(admitted), chunk):
        part = admitted[i:i + chunk]
        name = "admitted-%02d.jsonl" % (i // chunk + 1)
        with (PUB / "data" / "dedup-index" / name).open("w", encoding="utf-8") as fh:
            for e in part:
                fh.write(json.dumps({k: v for k, v in e.items() if k != "text"},
                                    ensure_ascii=False) + "\n")
    print("index global : %d entrées officielles, %d admises en %d fichiers"
          % (len(official), len(admitted), (len(admitted) + chunk - 1) // chunk))

    # --- lots : on allège la provenance (le reste est dans sources/manifest.json)
    # Provenance minimale : la taille de l'envoi est plafonnée par le connecteur.
    # L'empreinte SHA-256 de la source reste accessible par slug dans
    # sources/manifest-0N.jsonl ; le niveau de preuve est porté par « verification ».
    KEEP = ("lot", "source_slug", "locator", "offset", "verification")
    manifest = json.loads((ROOT / "data" / "lots" / "manifest.json").read_text(encoding="utf-8"))
    for lot in manifest["lots"]:
        src = ROOT / lot["app_file"]
        if src.exists():
            shutil.copy2(src, PUB / lot["app_file"])
        cand = ROOT / lot["candidates_file"]
        if cand.exists():
            # Le connecteur refuse un envoi de plus de ~450 Ko : le fichier de provenance
            # est donc découpé en deux moitiés, que les outils relisent par motif.
            lines = [l for l in cand.read_text(encoding="utf-8").splitlines() if l.strip()]
            stem = Path(lot["candidates_file"]).stem.replace(".candidates", "")
            half = (len(lines) + 1) // 2
            for part, chunk in enumerate((lines[:half], lines[half:]), 1):
                name = "data/lots/%s.candidates.%d.jsonl" % (stem, part)
                with (PUB / name).open("w", encoding="utf-8") as fh:
                    for line in chunk:
                        r = json.loads(line)
                        prov = r.get("_p", {})
                        r["_p"] = {k: prov[k] for k in KEEP if k in prov}
                        fh.write(json.dumps(r, ensure_ascii=False) + "\n")
        # Les preuves (offset, empreinte, contexte) restent locales : tools/verify_sources.py
        # les régénère à partir des sources, et la provenance équivalente est dans `_p`.
    (PUB / "data" / "lots" / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")

    # --- sources (allégé : les « subjects » complets restent dans le manifeste local)
    manifest = json.loads((ROOT / "sources" / "manifest.json").read_text(encoding="utf-8"))
    light = []
    for src in manifest["sources"]:
        s2 = {k: v for k, v in src.items() if k != "subjects"}
        s2["subjects_hint"] = (src.get("subjects") or "")[:120]
        light.append(s2)
    # Le manifeste est découpé en parties JSONL : chaque partie tient dans un envoi.
    parts = [light[i:i + 250] for i in range(0, len(light), 250)]
    for i, part in enumerate(parts, 1):
        with (PUB / "sources" / ("manifest-%02d.jsonl" % i)).open("w", encoding="utf-8") as fh:
            for src in part:
                fh.write(json.dumps(src, ensure_ascii=False) + "\n")
    (PUB / "sources" / "README.md").write_text(
        "# Manifeste des sources\n\n"
        "`manifest-01.jsonl` .. `manifest-%02d.jsonl` : une source par ligne "
        "(URL, empreinte SHA-256, langue, statut de droits, dates de l'auteur).\n\n"
        "Pour reconstituer `manifest.json` :\n\n"
        "```sh\npython3 tools/merge_manifest.py sources\n```\n" % len(parts),
        encoding="utf-8")

    # --- descripteur de reconstruction de l'index global
    manifest_lots = json.loads((PUB / "data" / "lots" / "manifest.json").read_text(encoding="utf-8"))
    spec = [{"kind": "app", "path": "data/official-index.jsonl", "corpus": "official-index",
             "branch": "main", "sha": "48d1b28a6c2dee5b72ff9e619f9199cbcd33b930"}]
    for lot in manifest_lots["lots"]:
        spec.append({"kind": "app", "path": lot["app_file"], "corpus": "lots-minimax",
                     "branch": "minimax/editorial-citations-5000-20261108"})
    (PUB / "data" / "dedup-spec.json").write_text(json.dumps(spec, ensure_ascii=False, indent=1),
                                                  encoding="utf-8")

    # --- rapports
    report = [json.loads(l) for l in (ROOT / "data" / "dedup-report.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]
    counts: dict[str, int] = {}
    for r in report:
        counts[r["verdict"]] = counts.get(r["verdict"], 0) + 1
    non_new = [r for r in report if r["verdict"] != "NEW"]
    (PUB / "reports" / "dedup-non-new.jsonl").write_text(
        "\n".join(json.dumps(r, ensure_ascii=False) for r in non_new) + "\n", encoding="utf-8")
    (PUB / "reports" / "dedup-summary.json").write_text(json.dumps({
        "candidats_examines": len(report),
        "par_verdict": counts,
        "note": ("Le rapport complet (tous les candidats) n'est pas versionné : il fait 1,9 Mo. "
                 "Les décisions non-NEW sont conservées ici, les NEW se reconstruisent par "
                 "tools/dedup.py check."),
    }, ensure_ascii=False, indent=1), encoding="utf-8")

    total = 0
    for p in sorted(PUB.rglob("*")):
        if p.is_file():
            total += p.stat().st_size
    print("ensemble à publier : %d fichiers, %.1f Ko" % (sum(1 for p in PUB.rglob('*') if p.is_file()), total / 1024))
    big = [(p.relative_to(PUB), p.stat().st_size // 1024) for p in PUB.rglob("*") if p.is_file() and p.stat().st_size > 850_000]
    for name, size in sorted(big, key=lambda x: -x[1]):
        print("  volumineux : %s (%d Ko)" % (name, size))


if __name__ == "__main__":
    main()
