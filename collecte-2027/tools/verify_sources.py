#!/usr/bin/env python3
"""Preuve documentaire : chaque citation est retrouvée dans son fichier source.

Pour chaque entrée admise, on rouvre le texte public d'origine, on le normalise
(comparaison insensible à la coupure des lignes, aux guillemets, aux appels de note)
et on vérifie que le texte de la citation s'y trouve literally, en donnant l'offset.

C'est le contrôle « opened_text_match » du référentiel de l'application : sans cela,
une citation n'est pas « sourcée ».
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOOTNOTE_RE = re.compile(r"\s*[\(\[]\s*(?:\d{1,4}|[a-z]|[ivx]{1,4}|\*)\s*[\)\]]")
BRACKET_RE = re.compile(r"\[\d{1,4}\]")
WS_RE = re.compile(r"\s+")
PUNCT_MAP = {"’": "'", "‘": "'", "“": '"', "”": '"',
             "–": "-", "—": "-", "…": "..."}


def norm(text: str) -> str:
    t = text
    for a, b in PUNCT_MAP.items():
        t = t.replace(a, b)
    t = FOOTNOTE_RE.sub("", t)
    t = BRACKET_RE.sub("", t)
    t = t.replace("_", " ")
    t = t.replace("«", "").replace("»", "")
    t = re.sub(r"-{2,}", "- ", t)
    t = re.sub(r"\s*([;:!?])\s*", r" \1 ", t)
    t = re.sub(r"\s+([,.])", r"\1", t)
    t = re.sub(r"([,.])(?=[^\s\d])", r"\1 ", t)
    t = re.sub(r"\s+([.!?,;:])", r"\1", t)
    t = WS_RE.sub(" ", t).strip()
    return t


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--candidates", nargs="+", required=True)
    ap.add_argument("--out-dir", default=str(ROOT / "data" / "lots"))
    ap.add_argument("--report", default=str(ROOT / "reports" / "source-proof.txt"))
    args = ap.parse_args()

    manifest = json.loads((ROOT / "sources" / "manifest.json").read_text(encoding="utf-8"))
    sources = {s["slug"]: s for s in manifest["sources"]}
    cache: dict[str, str] = {}
    hashes: dict[str, str] = {}

    def source_text(slug: str) -> str | None:
        if slug not in cache:
            src = sources.get(slug)
            if not src:
                cache[slug] = ""
            else:
                p = ROOT / src["file"]
                if not p.exists():
                    cache[slug] = ""
                else:
                    raw = p.read_bytes()
                    hashes[slug] = hashlib.sha256(raw).hexdigest()
                    cache[slug] = norm(raw.decode("utf-8", errors="replace"))
        return cache[slug]

    total = ok = 0
    failures: list[str] = []
    for path in args.candidates:
        p = Path(path)
        out = Path(args.out_dir) / (p.stem.replace(".candidates", "") + ".proofs.jsonl")
        out.parent.mkdir(parents=True, exist_ok=True)
        with out.open("w", encoding="utf-8") as fh:
            for line in p.read_text(encoding="utf-8").splitlines():
                if not line.strip():
                    continue
                r = json.loads(line)
                total += 1
                slug = r["_p"]["source_slug"]
                st = source_text(slug)
                needle = norm(r["t"])
                idx = st.find(needle) if st and needle else -1
                if idx >= 0:
                    ok += 1
                    proof = {
                        "id": r["id"],
                        "verification": "opened_text_match",
                        "source_slug": slug,
                        "source_sha256": hashes.get(slug, ""),
                        "offset": idx,
                        "context": st[max(0, idx - 120): idx + len(needle) + 120],
                    }
                else:
                    failures.append("%s (%s)" % (r["id"], slug))
                    proof = {
                        "id": r["id"],
                        "verification": "not_found",
                        "source_slug": slug,
                        "source_sha256": hashes.get(slug, ""),
                        "offset": -1,
                    }
                fh.write(json.dumps(proof, ensure_ascii=False) + "\n")
    print("citations vérifiées : %d / %d retrouvées dans leur source (%.1f %%)"
          % (ok, total, 100.0 * ok / max(1, total)))
    if failures:
        print("non retrouvées :", len(failures))
        for f in failures[:15]:
            print("  -", f)
    Path(args.report).parent.mkdir(parents=True, exist_ok=True)
    Path(args.report).write_text("\n".join(failures), encoding="utf-8")


if __name__ == "__main__":
    main()
