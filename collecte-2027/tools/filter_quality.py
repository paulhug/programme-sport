#!/usr/bin/env python3
"""Filtre de qualité des citations.

Une citation retenue doit se lire *seule* : elle ne renvoie ni à un personnage, ni à une
scène, ni à un personnage de l'intrigue. On s'appuie sur le vocabulaire du corpus :
un mot écrit en majuscule dont la forme minuscule n'apparaît nulle part dans les textes
est un nom propre — donc un ancrage narratif qui disqualifie la phrase.
"""
from __future__ import annotations

import json
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "sources" / "texts"

# Majuscules tolérées : notions abstraites, noms de pays, divinité.
ALLOWED_CAPS = {
    "dieu", "dieu", "jesus", "christ", "jésus", "france", "paris", "rome", "orient",
    "occident", "europe", "asie", "afrique", "amérique", "amérique", "monde", "english",
    "français", "françaises", "latin", "grec", "greece", "grèce", "espagne", "italie",
    "allemagne", "angleterre", "russie", "chine", "japon", "inde", "égypte", "sparte",
    "athènes", "athenes", "bible", "église", "egglise", "église", "dieu",
}

INTERJECTIONS = re.compile(
    r"^(ah|ha|eh|oh|ho|hein|bah|fi|voilà|voila|bon|allô|allo|bonté|bonté|parbleu|"
    r"comment\?|quoi\?|hein\?|ah bon|eh bien|ma foi|mon Dieu|monsieur|madame)\b", re.IGNORECASE)

FAMILY_REFS = re.compile(
    r"\b(votre|ton|ta|tes|vos|mon|ma|mes|notre|nos)\s+"
    r"(père|mère|fils|fille|frère|sœur|soeur|femme|mari|épouse|epouse|oncle|tante|"
    r"maître|maitre|héritier|heritier)\b", re.IGNORECASE)

DANGLING = re.compile(r"\b(celui|celle|ceux|celles|celui-ci|celle-ci|lui|eux)\s+[a-zà-ÿ]")

TOKEN_RE = re.compile(r"[A-Za-zÀ-ÿŒœ]+")
# Orthographe d'Ancien français : illisible pour une citation contemporaine.
ARCHAIC_WORDS = re.compile(
    r"\b(auoir|vostre|faict|aussy|luy|ceulx|pource|despechez|s[çc]avoir|auroit|"
    r"auroient|n'en fault|à quoy|de quoy|parquoy|ceste|icelui|icelle|ledit|ledicte|"
    r"l'ha|ne fault|point de quoy|faictes|seroit|feroit|ponct)\b", re.IGNORECASE)


def fold(t: str) -> str:
    t = unicodedata.normalize("NFKD", t)
    return "".join(c for c in t if not unicodedata.combining(c)).lower()


def build_vocabulary(sources: list[str]) -> set[str]:
    """Mots écrits en minuscule dans le corpus : tout le reste est un nom propre."""
    vocab: set[str] = set()
    for rel in sources:
        p = ROOT / rel
        if not p.exists():
            continue
        text = p.read_text(encoding="utf-8", errors="replace")
        for m in TOKEN_RE.finditer(text):
            word = m.group(0)
            if word[:1].islower():
                vocab.add(fold(word))
    return vocab


def proper_nouns(text: str, vocab: set[str]) -> list[str]:
    out = []
    for m in TOKEN_RE.finditer(text):
        word = m.group(0)
        if not word[:1].isupper():
            continue
        low = fold(word)
        if low in vocab or low in ALLOWED_CAPS:
            continue
        out.append(word)
    return out


def assess(text: str, vocab: set[str]) -> tuple[bool, list[str]]:
    """Retourne (admissible, raisons du rejet)."""
    reasons: list[str] = []
    words = text.split()
    n = len(words)
    if n < 8:
        reasons.append("trop courte")
    if n > 45:
        reasons.append("trop longue")
    if INTERJECTIONS.match(text):
        reasons.append("interjection de dialogue")
    if FAMILY_REFS.search(text):
        reasons.append("référence familiale")
    if DANGLING.search(text):
        reasons.append("référence suspendue")
    props = proper_nouns(text, vocab)
    if props:
        reasons.append("nom propre (%s)" % ", ".join(sorted(set(props))[:3]))
    if re.search(r"\b(paroles?|parle|parlé|répliqua|répondit|dit-il|dit-elle|ajouta)\b", text, re.IGNORECASE):
        reasons.append("narration")
    if re.search(r"\w+-t-(?:il|elle|on|ils|elles)\b", text, re.IGNORECASE):
        reasons.append("narration")
    if ARCHAIC_WORDS.search(text):
        reasons.append("orthographe ancienne")
    return (not reasons), reasons


def main() -> None:
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--candidates", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--report", default="")
    args = ap.parse_args()

    manifest = json.loads((ROOT / "sources" / "manifest.json").read_text(encoding="utf-8"))
    vocab = build_vocabulary([s["file"] for s in manifest["sources"]])
    print("vocabulaire :", len(vocab), "mots")

    rows = [json.loads(l) for l in Path(args.candidates).read_text(encoding="utf-8").splitlines() if l.strip()]
    kept = 0
    rejects: dict[str, int] = {}
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("w", encoding="utf-8") as fh:
        for r in rows:
            ok, why = assess(r.get("t", ""), vocab)
            if not ok:
                for w in why:
                    key = w.split("(")[0].strip()
                    rejects[key] = rejects.get(key, 0) + 1
                continue
            fh.write(json.dumps(r, ensure_ascii=False) + "\n")
            kept += 1
    print("candidats :", len(rows), "-> retenus :", kept)
    for k, v in sorted(rejects.items(), key=lambda kv: -kv[1]):
        print("   rejet %-28s %6d" % (k, v))
    if args.report:
        Path(args.report).write_text(json.dumps(rejects, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
