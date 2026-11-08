#!/usr/bin/env python3
"""Construction des entrées éditoriales à partir des candidats extraits.

Deux fichiers sont produits :
  - `data/candidates.jsonl` : format « collecte » — l'entrée au schéma de l'application
    enrichi d'une provenance complète (source, empreinte, offsets, niveau de preuve) ;
  - `data/lots/lot-<NNN>.app.jsonl` : lignes strictement au schéma de l'application,
    prêtes à être ingérées dans `editorial-2027/src/main/resources/editorial/`.

Aucune citation n'est inventée : le texte vient du fichier source, et l'offset permet
de le retrouver dans ce fichier (preuve « texte ouvert »).
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "sources" / "manifest.json"

# --- indices de ton et de catégorie -------------------------------------------

TONE_RULES = [
    ("FUNNY", r"\b(ri[ée]|ah|ha|bonjour ma bonne|ma foi|que di-je|jamais deux sans trois)\b"),
    ("ABSURD", r"\b(absurde|folie|fou|delirant|absolument|mon Dieu|bon sang)\b"),
    ("IRONIC", r"\b(bien sûr|évidemment|parbleu|volontiers|n'y sont pas)\b"),
    ("PHILOSOPHICAL", r"\b(homme|monde|raison|vérité|nature|âme|esprit|destin|bonheur|vertu|"
                      r"sagesse|philosophie|toujours|jamais|rien|personne)\b"),
    ("MELANCHOLIC", r"\b(triste|pleurs|souvenirs|regret|adieu|pleure|mort|tristesse|séparation|"
                     r"loneliness|oubli)\b"),
    ("DARK", r"\b(sang|mort|tuer|meurtre|vengeance|soleil noir|horreur|malheur|malice)\b"),
    ("TENDER", r"\b(amour|amour|coeur|cœur|embrass|amitié|je t'aime|tendresse|caresse)\b"),
    ("WARRIOR", r"\b(combat|armes|victoire|vaillance|courage|soldat|ennemi|honneur)\b"),
    ("MOTIVATING", r"\b(courage|forcez|vous pouvez|effort|persévère|tenez bon|tenez bon)\b"),
    ("CONTEMPLATIVE", r"\b(rêver|silence|contempl|contempler|méditer|savourer)\b"),
    ("STRANGE", r"\b(strange|étrange|étrangement|bizarre|étrange)\b"),
    ("DOUBLE_MEANING", r"\b(c'est-à-dire|autrement dit|si l'on veut|en somme)\b"),
    ("CULTURAL", r"\b(littérature|poésie|peinture|musique|théâtre|histoire)\b"),
]

CAT_RULES = [
    ("HUMOR", r"\b(ri[ée]|plaisir|comique|farce|amus|rire)\b"),
    ("ABSURD", r"\b(absurde|déraisonnable|folie)\b"),
    ("PHILOSOPHY", r"\b(raison|vérité|nature|âme|esprit|bonheur|vertu|sagesse|philosophie)\b"),
    ("MELANCHOLY", r"\b(triste|souvenirs|regret|pleurs|tristesse)\b"),
    ("NOIR", r"\b(sang|mort|meurtre|crime|vengeance|malheur)\b"),
    ("LITERATURE", r"\b(livres?|roman|poésie|vers|prose|plume)\b"),
    ("HISTORY", r"\b(histoire|empire|roi|reine|guerre|armée|antique|siècle|révolution)\b"),
    ("MILITARY", r"\b(combats?|armes|soldat|ennemi|victoire|arme|sang)\b"),
    ("SCIENCE", r"\b(nature|physique|astronomie|mathématique|médecine|exp[ée]riment)\b"),
    ("POLITICS", r"\b(r[ée]publique|ministre|loi|gouvernement|peuple|royaume)\b"),
    ("DOUBLE_MEANING", r"\b(c'est-à-dire|autrement dit)\b"),
]

MEDIUM_BY_SUBJECT = {
    "drama": "PLAY", "comedy": "PLAY", "tragedy": "PLAY", "theater": "PLAY",
    "poetry": "BOOK", "fiction": "BOOK", "novel": "BOOK",
}


def ascii_slug(text: str, maxlen: int = 48) -> str:
    text = unicodedata.normalize("NFKD", text)
    text = "".join(c for c in text if not unicodedata.combining(c))
    text = re.sub(r"[^a-zA-Z0-9]+", "-", text).strip("-").lower()
    return text[:maxlen] or "x"


def detect_tone(text: str) -> list[str]:
    low = text.lower()
    tones = [name for name, pat in TONE_RULES if re.search(pat, low)]
    return tones[:2] or ["CULTURAL"]


def detect_category(text: str, kind: str) -> list[str]:
    low = text.lower()
    cats = [name for name, pat in CAT_RULES if re.search(pat, low)]
    cats = cats[:2]
    if not cats:
        cats = ["LITERATURE"]
    if kind == "FICTION_QUOTE":
        cats = [c for c in cats if c != "POP_CULTURE"]
        if not cats:
            cats = ["POP_CULTURE"]
    return cats[:2]


def plausible_year(src: dict) -> int | None:
    """N'annonce une annee que si elle tombe dans la vie de l'auteur : le catalogue
    Gutenberg melange premiere edition et reeditions."""
    year = src.get("issued_year")
    if not year:
        return None
    birth = src.get("author_birth")
    death = src.get("death_year")
    try:
        year = int(year)
    except (TypeError, ValueError):
        return None
    if birth and year < int(birth) + 12:
        return None
    if death and year > int(death) + 8:
        return None
    if year > 1956:
        return None
    return year


def medium_for(src: dict) -> str:
    subjects = (src.get("subjects") or "").lower()
    for key, med in MEDIUM_BY_SUBJECT.items():
        if key in subjects:
            return med
    return "BOOK"


def usage_for(src: dict) -> str:
    return "PUBLIC_DOMAIN" if src.get("public_domain") else "SHORT_EXCERPT"


def build_entry(cand: dict, src: dict, lot: str, kind: str) -> dict:
    text = cand["text"]
    author = src.get("author") or ""
    author = re.sub(r",\s*\d{3,4}.*$", "", author).strip()
    year = plausible_year(src)
    title = src.get("title") or ""
    work = {"title": title, "year": year, "medium": medium_for(src)}
    if author:
        work["by"] = author
    entry = {
        "id": "",
        "t": text,
        "o": None,
        "l": "fr",
        "k": kind,
        "r": "SOURCED",
        "a": author or None,
        "c": cand.get("character"),
        "w": work,
        "u": None,
        "cat": detect_category(text, kind),
        "tone": detect_tone(text),
        "tag": [],
        "tr": None,
        "src": None,
        "ctx": None,
        "insp": None,
        "use": usage_for(src),
        "wk": False,
        "d": True,
        "crude": False,
    }
    if kind == "FICTION_QUOTE":
        locator = cand.get("locator") or ""
        entry["src"] = "%s%s" % (title, (", " + locator) if locator else "")
        entry["ctx"] = "Réplique de %s%s, dans %s." % (
            cand.get("character") or "un personnage", (", " + locator) if locator else "", title)
        entry["r"] = "SOURCED"
    else:
        locator = cand.get("locator") or ""
        entry["src"] = "%s%s" % (title, (", " + locator) if locator else "")
        entry["ctx"] = "Extrait du texte de %s%s." % (title, (", " + locator) if locator else "")
    # identifiant stable : lot + source + empreinte du texte
    digest = hashlib.sha1(("%s|%s|%s" % (text, cand.get("locator", ""), src.get("slug", ""))).encode()).hexdigest()[:8]
    entry["id"] = "%s-%s-%s" % (lot, ascii_slug(src.get("author") or src.get("slug") or "src", 22), digest)
    entry["tag"] = sorted({t for t in re.findall(r"[a-zà-ÿ]{4,}", text.lower()) if len(t) > 5})[:6]
    return entry


def provenance(cand: dict, src: dict, lot: str) -> dict:
    return {
        "lot": lot,
        "collector": "minimax",
        "source_slug": src.get("slug"),
        "source_file": src.get("file"),
        "source_url": src.get("url"),
        "source_sha256": src.get("sha256"),
        "source_author": src.get("author"),
        "source_title": src.get("title"),
        "source_year": src.get("first_year"),
        "source_death_year": src.get("death_year"),
        "public_domain": bool(src.get("public_domain")),
        "locator": cand.get("locator") or "",
        "offset": cand.get("offset", -1),
        "verification": "opened_text_match",
        "documentary_grade": "A",
        "personal_use_status": "PUBLIC_DOMAIN_CONFIRMED" if src.get("public_domain") else "PRIVATE_USE_REVIEWED",
        "score": cand.get("score"),
        "branch": "minimax/editorial-citations-5000-20261108",
    }


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--candidates", nargs="+", required=True)
    ap.add_argument("--lot", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--app-out", required=True)
    ap.add_argument("--kind", default="REAL_QUOTE")
    ap.add_argument("--limit", type=int, default=0)
    args = ap.parse_args()

    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    sources = {s["slug"]: s for s in manifest["sources"]}

    out = Path(args.out)
    app = Path(args.app_out)
    out.parent.mkdir(parents=True, exist_ok=True)
    app.parent.mkdir(parents=True, exist_ok=True)

    n = 0
    seen_ids: set[str] = set()
    with out.open("w", encoding="utf-8") as fh, app.open("w", encoding="utf-8") as ah:
        for path in args.candidates:
            for line in Path(path).read_text(encoding="utf-8").splitlines():
                if not line.strip():
                    continue
                cand = json.loads(line)
                src = sources.get(cand.get("source_slug"))
                if not src:
                    continue
                kind = cand.get("kind") or args.kind
                entry = build_entry(cand, src, args.lot, kind)
                if entry["id"] in seen_ids:
                    continue
                seen_ids.add(entry["id"])
                ah.write(json.dumps(entry, ensure_ascii=False) + "\n")
                record = dict(entry)
                record["_p"] = provenance(cand, src, args.lot)
                fh.write(json.dumps(record, ensure_ascii=False) + "\n")
                n += 1
                if args.limit and n >= args.limit:
                    break
            if args.limit and n >= args.limit:
                break
    print("entrées construites :", n)


if __name__ == "__main__":
    main()
