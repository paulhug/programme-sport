#!/usr/bin/env python3
"""Contrôle qualité des entrées éditoriales.

Port fidèle de `EditorialCorpus.validate()` (module `editorial-2027` de l'application,
`editorial-2027/src/main/kotlin/com/programmesport/editorial/EditorialCorpus.kt`) :
mêmes règles, mêmes messages, afin que les lots produits ici passent les tests éditoriaux
de l'application sans retouche.

    python3 tools/validate_entries.py --entries data/lots/lot-001.app.jsonl
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

MAX_DAILY_CHARS = 420
MAX_EXCERPT_WORDS = 45
MAX_TITLE_WORDS = 8
BANNED_TITLES = ["Rise. Grind", "Grind. Conquer", "Conquer. Repeat", "No pain no gain", "Beast mode"]
ID_RE = re.compile(r"^[a-z0-9]+(-[a-z0-9]+)*$")

KINDS = {"REAL_QUOTE", "FICTION_QUOTE", "SCRIPTURE", "PROVERB", "ORIGINAL", "FICTIONAL_DIALOGUE"}
RELIABILITIES = {"SOURCED", "ATTRIBUTED", "UNCERTAIN", "ORIGINAL"}
USAGES = {"SHORT_EXCERPT", "PUBLIC_DOMAIN", "OWN"}
MEDIUMS = {"FILM", "SERIES", "GAME", "COMIC", "ANIMATION", "BOOK", "SPEECH", "INTERVIEW",
           "SCRIPTURE", "SONG", "LETTER", "PLAY"}
CATEGORIES = {
    "CINEMA", "SERIES", "VIDEO_GAMES", "COMICS", "ANIMATION", "POP_CULTURE", "PHILOSOPHY",
    "SPIRITUALITY", "SCRIPTURE", "HISTORY", "POLITICS", "LITERATURE", "SCIENCE", "SPORT",
    "BODYBUILDING", "COMBAT", "MOTIVATION", "MILITARY", "PROVERBS", "HUMOR", "ABSURD",
    "MELANCHOLY", "NOIR", "DOUBLE_MEANING", "ORIGINAL", "FICTIONAL_DIALOGUE", "MUSIC",
}
TONES = {"MOTIVATING", "WARRIOR", "PHILOSOPHICAL", "CONTEMPLATIVE", "DARK", "ABSURD",
         "FUNNY", "MELANCHOLIC", "STRANGE", "IRONIC", "DOUBLE_MEANING", "OFFBEAT",
         "CULTURAL", "TENDER"}


def words(s: str) -> int:
    return len([w for w in re.split(r"\s+", s) if w.strip()])


def validate_entry(e: dict, seen_ids: set[str]) -> list[str]:
    out: list[str] = []
    eid = e.get("id", "")
    if eid in seen_ids:
        out.append("%s : identifiant en double" % eid)
    seen_ids.add(eid)
    if not ID_RE.match(eid or ""):
        out.append("%s : identifiant invalide (minuscules, chiffres, tirets)" % eid)
    text = e.get("t", "") or ""
    if not text.strip():
        out.append("%s : texte vide" % eid)
    lang = e.get("l", "fr")
    kind = e.get("k")
    rel = e.get("r")
    use = e.get("use")
    original = e.get("o")
    translation = e.get("tr")
    author = e.get("a")
    character = e.get("c")
    work = e.get("w")
    source = e.get("src")
    cats = e.get("cat") or []
    tones = e.get("tone") or []

    if kind not in KINDS:
        out.append("%s : nature inconnue (%s)" % (eid, kind))
    if rel not in RELIABILITIES:
        out.append("%s : fiabilité inconnue (%s)" % (eid, rel))
    if use not in USAGES:
        out.append("%s : régime d'usage inconnu (%s)" % (eid, use))
    if work and work.get("medium") and work["medium"] not in MEDIUMS:
        out.append("%s : support inconnu (%s)" % (eid, work["medium"]))
    for c in cats:
        if c not in CATEGORIES:
            out.append("%s : catégorie inconnue (%s)" % (eid, c))
    for t in tones:
        if t not in TONES:
            out.append("%s : ton inconnu (%s)" % (eid, t))

    if use == "SHORT_EXCERPT" and words(original or text) > MAX_EXCERPT_WORDS:
        out.append("%s : extrait trop long pour une œuvre protégée" % eid)
    if lang != "fr" and original is None and kind not in {"ORIGINAL", "FICTIONAL_DIALOGUE"}:
        out.append("%s : original manquant (langue %s)" % (eid, lang))
    if lang != "fr" and translation is None:
        out.append("%s : traducteur non indiqué" % eid)
    if kind in {"ORIGINAL", "FICTIONAL_DIALOGUE"}:
        if rel != "ORIGINAL":
            out.append("%s : un texte inventé est ORIGINAL, jamais attribué" % eid)
        if use != "OWN":
            out.append("%s : un texte inventé est OWN" % eid)
        if author is not None or character is not None:
            out.append("%s : un texte inventé n'a ni auteur ni personnage réels" % eid)
        if kind == "FICTIONAL_DIALOGUE" and not e.get("insp"):
            out.append("%s : dialogue fictif sans inspiration déclarée" % eid)
    if kind == "FICTION_QUOTE":
        if work is None:
            out.append("%s : réplique sans œuvre" % eid)
        if character is None:
            out.append("%s : réplique sans personnage" % eid)
    if kind == "REAL_QUOTE" and author is None:
        out.append("%s : citation sans auteur" % eid)
    if kind == "SCRIPTURE" and source is None:
        out.append("%s : verset sans référence" % eid)
    if rel == "ORIGINAL" and kind not in {"ORIGINAL", "FICTIONAL_DIALOGUE"}:
        out.append("%s : fiabilité ORIGINAL réservée aux textes inventés" % eid)
    if rel == "SOURCED" and source is None and work is None:
        out.append("%s : « source précise » sans source" % eid)
    if not cats or not tones:
        out.append("%s : catégorie ou ton manquant" % eid)
    if not e.get("d") and not e.get("wk"):
        out.append("%s : ni phrase du jour ni titre de semaine" % eid)
    if e.get("d") and len(text) > MAX_DAILY_CHARS:
        out.append("%s : trop long pour une phrase du jour" % eid)
    if e.get("wk") and words(text) > MAX_TITLE_WORDS:
        out.append("%s : titre de semaine trop long" % eid)
    if e.get("wk") and any(b.lower() in text.lower() for b in BANNED_TITLES):
        out.append("%s : titre de semaine banni (cliché)" % eid)
    return out


def validate_file(path: Path) -> tuple[int, list[str]]:
    seen: set[str] = set()
    problems: list[str] = []
    n = 0
    for i, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = line.strip()
        if not line or line.startswith("//"):
            continue
        try:
            e = json.loads(line)
        except json.JSONDecodeError as exc:
            problems.append("ligne %d : JSON invalide (%s)" % (i, exc))
            continue
        n += 1
        problems.extend(validate_entry(e, seen))
    return n, problems


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--entries", nargs="+", required=True)
    ap.add_argument("--report", default="")
    args = ap.parse_args()
    total = 0
    all_problems: list[str] = []
    for p in args.entries:
        n, problems = validate_file(Path(p))
        total += n
        all_problems.extend(problems)
        print("%-46s %6d entrées  %4d problème(s)" % (Path(p).name, n, len(problems)))
    print("total :", total, "entrées ;", len(all_problems), "problème(s)")
    for p in all_problems[:40]:
        print("  -", p)
    if args.report:
        Path(args.report).write_text("\n".join(all_problems), encoding="utf-8")
    raise SystemExit(1 if all_problems else 0)


if __name__ == "__main__":
    main()
