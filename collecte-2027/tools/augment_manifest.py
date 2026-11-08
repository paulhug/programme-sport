#!/usr/bin/env python3
"""Complète le manifeste : dates d'auteur, statut de domaine public, sujets.

Le statut de droits décide du régime d'usage dans l'app :
  - auteur mort depuis plus de 70 ans  -> PUBLIC_DOMAIN (texte intégral freely stockable) ;
  - auteur plus récent               -> SHORT_EXCERPT (extrait court, attribué, <= 45 mots).
"""
from __future__ import annotations

import csv
import gzip
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG = ROOT / "sources" / "pg_catalog.csv.gz"
MANIFEST = ROOT / "sources" / "manifest.json"


def norm(a: str) -> str:
    return re.sub(r"[^a-zà-ÿ]", "", (a or "").lower())


def load_catalog() -> dict[str, dict]:
    out: dict[str, dict] = {}
    if not CATALOG.exists():
        return out
    with gzip.open(CATALOG, "rt", encoding="utf-8", errors="replace") as fh:
        for row in csv.DictReader(fh):
            if row.get("Type") != "Text":
                continue
            out[str(row.get("Text#"))] = row
    return out


def years(raw: str) -> tuple[int | None, int | None]:
    nums = re.findall(r"\b(1[0-9]{3}|20[0-2][0-9])\b", raw or "")
    nums = [int(n) for n in nums]
    if len(nums) >= 2:
        return nums[0], nums[1]
    if len(nums) == 1:
        return nums[0], None
    return None, None


def main() -> None:
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    catalog = load_catalog()
    changed = 0
    for src in manifest["sources"]:
        gid = str(src.get("gutenberg_id") or "")
        if not gid:
            m = re.search(r"/(?:pg)?(\d+)\.txt", src.get("url", ""))
            gid = m.group(1) if m else ""
        row = catalog.get(gid)
        if not row:
            continue
        src["gutenberg_id"] = gid
        raw = row.get("Authors", "")
        src["author_raw"] = raw
        first, death = years(raw)
        src["first_year"] = first
        src["author_birth"] = first
        # année d'édition du texte (peut être une réedition : le filtre de plausibilité tranche)
        try:
            src["issued_year"] = int((row.get("Issued") or "").split("-")[0][:4])
        except ValueError:
            src["issued_year"] = None
        src["death_year"] = death
        src["subjects"] = (row.get("Subjects") or "")[:400]
        if death:
            src["public_domain"] = death < 1956
        else:
            src["public_domain"] = False
        changed += 1
    manifest["count"] = len(manifest["sources"])
    MANIFEST.write_text(json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
    pd = sum(1 for s in manifest["sources"] if s.get("public_domain"))
    print("manifeste complété :", changed, "sources ; domaine public :", pd)


if __name__ == "__main__":
    main()
