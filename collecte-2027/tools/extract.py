#!/usr/bin/env python3
"""Extraction des citations candidates depuis les textes publics téléchargés.

Principe : rien n'est inventé. Chaque candidate est découpée *dans* le texte local,
conservant ses offsets de caractères ; la provenance (unité, chapitre, lettre) est
reconstituée depuis les titres de section du texte. Un contrôle ultérieur
(`verify_sources.py`) revérifie chaque citation dans le fichier source.

Filtre de qualité : on privilégie les phrases qui ont du caractère (contradiction,
apostrophe, adresse au lecteur, généralisation) plutôt que la narration plate.
"""
from __future__ import annotations

import argparse
import json
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "sources" / "texts"

# --------------------------------------------------------------------------- segmentation

ROMAN = r"(?:[IVXLC]{1,6})"
HEADING_RE = re.compile(
    r"^(?:"
    r"(?:CHAPITRE|CHAPITRE|LIVRE|PARTIE|ACTE|SCÈNE|SCENE|TOME|SECTION|CHAPITRE)\s+[^\n]{0,60}"
    r"|" + ROMAN + r"[.)]\s+\S[^\n]{0,60}"
    r"|\d{1,4}[.)]\s+\S[^\n]{0,60}"
    r"|(?:MAXIME|MAXIMES|LETTRE|N[°o]|NUMÉRO|NUMERO|FAIT|SCENE|CHAPITRE)\s+[^\n]{0,60}"
    r")\s*$",
    re.IGNORECASE,
)
NUMBER_ONLY_RE = re.compile(r"^\s*(\d{1,4})[.)]?\s*$")
ROMAN_ONLY_RE = re.compile(r"^\s*" + ROMAN + r"[.)]?\s*$")
CONTENTS_RE = re.compile(r"table des mati|^\s*chapitre\s*$|^\s*page\s+\d|^\s*\d+\s*$", re.IGNORECASE)

BRACKET_RE = re.compile(r"\[\d{1,4}\]|\(\d{1,4}\)")
NOISE_RE = re.compile(
    r"(project gutenberg|www\.|http|\.com|\.net|\.org|©|copyright|"
    r"\btraduit par\b|\btraduction de\b|\bparis,?\s+\w+,?\s+éditeur|"
    r"\béditeur\b|\bimprimeur\b|\bdigitized\b|\bproofread\b|\btranscri)",
    re.IGNORECASE,
)

# --------------------------------------------------------------------------- phrases

ABBREV = {
    "m", "mr", "mme", "mlle", "dr", "prof", "st", "ste", "sir", "mme", "monsieur",
    "madame", "mademoiselle", "etc", "cf", "c'est-à-dire", "n", "no", "vol", "ch",
    "chap", "fig", "p", "pp", "an", "env", "qqch", "qqn", "av", "art",
}
SENT_SPLIT_RE = re.compile(r"(?<=[.!?…])[\"'»’)\]]*\s+")

STOP_OPENERS = {
    "il", "elle", "ils", "elles", "le", "la", "les", "un", "une", "des", "on", "mais",
    "et", "puis", "alors", "cependant", "toutefois", "enfin", "dans", "sur",
    "pour", "avec", "sans", "par", "de", "du", "au", "aux", "ce", "cet", "cette", "quand",
    "comme", "après", "avant", "depuis", "pendant", "tout", "tous", "toute", "bien",
}
# Pronoms suspendus : la phrase dépend du contexte, elle ne se cite pas seule.
DANGLING_OPENERS = {"lui", "eux", "ceux", "celles", "celui", "celle", "celui-ci", "icelui"}
ABSOLUTES = {"toujours", "jamais", "rien", "tout", "personne", "aucun", "aucune"}
CONTRAST = {"mais", "cependant", "toutefois", "tandis", "pourtant", "or"}
INTENSIFIERS = {"trop", "toujours", "jamais", "vraiment", "certainement", "peut-être"}
ADDRESS = {"vous", "tu", "on", "nous", "je", "me", "te", "se"}
GENERAL = {"tout", "tous", "toute", "chacun", "personne", "rien", "toujours", "jamais",
           "aucun", "nul", "nulle", "ce", "on", "qui", "que"}
SECOND_PERSON = {"vous", "tu", "votre", "ton", "vos", "tes"}
FIRST_PERSON = {"je", "j'", "me", "moi", "mon", "ma", "mes", "mien", "notre", "nos", "nous"}
# Généralisations explicites : ce qui rend la phrase transportable hors de son contexte.
GENERALIZERS = {"on", "chacun", "chacune", "toujours", "jamais", "rien", "personne",
                "nul", "aucun", "aucune", "tout", "tous", "toute", "toutes",
                "celui qui", "ceux qui", "ce qui", "ce que", "quiconque", "quoi qu'il"}
IMPERATIVE_MARKERS = {"ne", "n'", "ne vous", "ne te", "ne nous", "gardez", "croissez",
                      "souvenez", "visez", "fuyez", "écoutez", "voyez", "savourez",
                      "préparez", "considérez", "n'oubliez", "n'hésitez", "approchez"}
NARRATION_VERBS = {"dit", "dit-il", "dit-elle", "répondit", "répliqua", "demanda",
                   "réponda", "ajouta", "s'exclama", "continua", "reprit", "murmura",
                   "observa", "regarda", "entra", "sortit", "arriva", "prit", "posa",
                   "se leva", "s'approcha", "fit", "allait", "voulut", "put", "devait",
                   "pouvait", "semblait", "paraissait", "voulait", "savait"}
PAST_ENDINGS = ("ait", "aient", "èrent", "irent", "îmes", "îtes", "it", "irent")
ARCHAIC = {"poons", "auoir", "vostre", "faict", "aussy", "luy", "icy", "ceulx",
           "pource", "despechez", "sçavoir", "sçavoir", "auroit", "auroient",
           "n'en fault", "qu'il n'y a", "à quoy", "de quoy", "parquoy", "sy"}
NARRATION_MARKERS = ("dit", "dit-il", "répondit", "répliqua", "demanda", "réponda",
                     "ajouta", "s'exclama", "murmura", "observa", "continua", "reprit")


def split_sentences(paragraph: str) -> list[str]:
    """Découpe française : respecte les abréviations et les guillemets."""
    if not paragraph:
        return []
    parts = SENT_SPLIT_RE.split(paragraph)
    out: list[str] = []
    buf = ""
    for part in parts:
        cand = (buf + " " + part).strip() if buf else part.strip()
        if not cand:
            continue
        last_tok = re.split(r"[\s]", cand.rstrip(".!?…"))[-1].rstrip(".")
        if last_tok.lower() in ABBREV and not re.search(r"[.!?…]\s*$", cand):
            buf = cand
            continue
        out.append(cand)
        buf = ""
    if buf:
        out.append(buf)
    return [s for s in out if s.strip()]


FOOTNOTE_RE = re.compile(r"\s*\((?:\d{1,3}|[a-z]|[ivx]{1,4}|\*)\)")


def clean_text(t: str) -> str:
    """Nettoie la typographie : marqueurs de dialogue Gutenberg, espaces françaises."""
    t = FOOTNOTE_RE.sub("", t)
    t = BRACKET_RE.sub("", t)
    t = t.replace("’", "'").replace("‘", "'")
    t = t.replace("“", '"').replace("”", '"')
    # marqueurs de dialogue en tête (convention Gutenberg : _ ou —)
    t = re.sub(r"^[\s_—–\-«»\"'“”]+", "", t)
    # italiques Gutenberg : _mot_ -> mot
    t = re.sub(r"_([^_]{1,80})_", r"\1", t)
    t = t.replace("_", " ")
    # guillemets de fin isolés
    t = re.sub(r"[«»\"“”_]\s*$", "", t)
    t = t.replace("—", " - ").replace("–", " - ")
    t = re.sub(r"\s+", " ", t).strip()
    # ponctuation française : espace avant ; ! ? : , aucune espace avant . et ,
    t = re.sub(r"\s*([;:!?])\s*", r" \1 ", t)
    t = re.sub(r"\s+([,])", r"\1", t)
    t = re.sub(r"\s+([.])", r"\1", t)
    t = re.sub(r"([,.])(?=[^\s\d])", r"\1 ", t)
    t = re.sub(r"[ \t]{2,}", " ", t)
    t = re.sub(r"\s+([.!?,;:])", r"\1", t)
    t = re.sub(r"\(\s+", "(", t)
    t = re.sub(r"\s+\)", ")", t)
    return t.strip()


def strip_quote_artifacts(t: str) -> str:
    """Retire les guillemets résiduels collés à la ponctuation (« ? »)."""
    t = re.sub(r"([!?.,;:])\s*[»\"”]", r"\1", t)
    t = re.sub(r"[«\"“]\s*([!?.,;:])", r"\1", t)
    return t.strip()


def word_count(t: str) -> int:
    return len([w for w in t.split() if w.strip()])


# --------------------------------------------------------------------------- scoring

def score_candidate(text: str, unit: str) -> tuple[float, list[str]]:
    """Note de quotabilité : on privilégie la phrase transportable (impératif, généralisation)
    et on sanctionne le récit au passé, qui ne se cite pas hors de son chapitre."""
    low = text.lower()
    words = [w for w in re.findall(r"[A-Za-zÀ-ÿ'’-]+", low)]
    n = len(words)
    if n < 6 or n > 45:
        return 0.0, ["longueur hors fenêtre"]
    wset = set(words)
    score = 0.0
    why: list[str] = []

    # --- socle : généralisation et.addresse
    if wset & GENERALIZERS:
        score += 2.0
        why.append("généralisation")
    if wset & SECOND_PERSON:
        score += 1.4
        why.append("adresse au lecteur")
    if wset & FIRST_PERSON:
        score -= 3.0
        why.append("confession à la première personne")
    if re.search(r"\b(hurla|s'exclama|répliqua|dit-il|dit-elle|demanda-t-il|répondit-il)\b", low) or re.search(r"-[ ]?t-?il\b|-t-elle\b", low):
        score -= 2.2
        why.append("narration")
    if re.search(r"\b(il n'y a|n'y a|ce n'est|c'est|voici|voilà)\b", low):
        score += 0.8
        why.append("mise en équation")
    if re.search(r"^(ne|n'|ne pas|ne vous|ne te)\b", low) or re.search(r"\bne (?:vous |te |vous-)?\w", low):
        score += 1.0
        why.append("interdiction / négation")
    if re.search(r"\b(mais|cependant|toutefois|pourtant|car|donc|ainsi|parce que)\b", low):
        score += 1.0
        why.append("charnière")
    if "?" in text:
        score += 0.4
        why.append("question")
    if ";" in text:
        score += 0.5
        why.append("articulation")

    # --- sanction du récit
    past = sum(1 for w in words if w.endswith(PAST_ENDINGS))
    if past >= 2:
        score -= 2.6
        why.append("récit au passé")
    if any(w in NARRATION_VERBS for w in words):
        score -= 2.0
        why.append("narration")
    if first_dangling(words):
        score -= 1.6
        why.append("référence suspendue")
    if first_proper(words):
        score -= 1.4
        why.append("sujet nommé")
    if len(re.findall(r"\b[A-ZÀ-Ÿ][a-zà-ÿ]+\b", text)) > max(2, n // 6):
        score -= 0.8
        why.append("trop de noms propres")
    if re.match(r"^[—\-–\s]", text):
        score -= 1.2
        why.append("énumération")
    if text.count(",") >= 4:
        score -= 0.6
        why.append("trop de coordinations")
    if len(set(words)) < max(4, n * 0.45):
        score -= 0.8
        why.append("répétition")
    if wset & ARCHAIC:
        score -= 3.0
        why.append("orthographe ancienne")

    # --- bonus de longueur
    if 10 <= n <= 30:
        score += 1.0
        why.append("longueur de citation")
    elif n > 34:
        score -= 0.6
    if words[0] not in STOP_OPENERS and words[0] not in DANGLING_OPENERS:
        score += 0.8
        why.append("ouverture affirmée")
    return score, why


def first_dangling(words: list[str]) -> bool:
    return bool(words) and words[0] in DANGLING_OPENERS


def first_proper(words: list[str]) -> bool:
    """Sujet nommé en tête : la phrase ne se comprend pas hors du récit."""
    if not words:
        return False
    w = words[0]
    if w in STOP_OPENERS or w in DANGLING_OPENERS:
        return False
    return w[0].isupper() and w not in {"ce", "cet", "cette", "quand", "comme", "si",
                                        "tant", "plus", "moins", "voici", "voilà"}


# --------------------------------------------------------------------------- extraction

def extract_file(path: Path, slug: str, meta: dict, max_per_book: int = 40,
                 min_score: float = 2.0) -> list[dict]:
    text = path.read_text(encoding="utf-8")
    blocks = re.split(r"\n\s*\n", text)
    locator = ""
    unit_kind = ""
    cands: list[dict] = []
    offset = 0
    pos = 0
    for block in blocks:
        start = text.find(block, pos)
        if start < 0:
            start = pos
        pos = start + len(block)
        raw = block.strip()
        if not raw:
            continue
        lines = [l.strip() for l in raw.split("\n") if l.strip()]
        head = lines[0]
        # repère de section
        if len(lines) == 1 and NUMBER_ONLY_RE.match(head):
            locator = "§ %s" % NUMBER_ONLY_RE.match(head).group(1)
            unit_kind = "number"
            continue
        if len(lines) == 1 and ROMAN_ONLY_RE.match(head):
            locator = head
            unit_kind = "roman"
            continue
        if len(lines) <= 2 and len(head) < 90 and not head.endswith((".", "!", "?", ";", ",")):
            if HEADING_RE.match(head) or (head.isupper() and len(head) < 70):
                locator = head
                unit_kind = "heading"
                continue
        if CONTENTS_RE.search(raw[:200]) and len(raw) < 400:
            continue
        joined = clean_text(" ".join(lines))
        if not joined or NOISE_RE.search(joined):
            continue
        for sent in split_sentences(joined):
            sent = strip_quote_artifacts(clean_text(sent))
            if not sent or NOISE_RE.search(sent):
                continue
            if sent.endswith((":", ",", ";", "!", "?")) and not sent.endswith(("!", "?")):
                continue
            if sent.count('"') % 2 or sent.count("«") != sent.count("»"):
                continue
            if len(sent) < 18:
                continue
            score, why = score_candidate(sent, locator)
            if score < min_score:
                continue
            cands.append({
                "text": sent,
                "locator": locator,
                "unit_kind": unit_kind,
                "score": round(score, 2),
                "why": why,
                "offset": text.find(sent[:60]) if len(sent) >= 60 else text.find(sent),
            })
    cands.sort(key=lambda c: -c["score"])
    return cands[:max_per_book]


def extract_verses(text: str, locator: str, meta: dict, max_verses: int = 60) -> list[dict]:
    """Extraction des vers : dans un bloc de lignes sans ponctuation terminale,
    chaque ligne est une unité susceptible d'être citée seule."""
    out: list[dict] = []
    blocks = re.split(r"\n\s*\n", text)
    for block in blocks:
        lines = [l.strip() for l in block.split("\n") if l.strip()]
        if len(lines) < 2:
            continue
        if any(NOISE_RE.search(l) for l in lines):
            continue
        if any(l.endswith((".", "!", "?", ":", ";", ",")) for l in lines):
            continue
        if len(lines) > 12:
            continue
        for l in lines:
            words = l.split()
            if not (5 <= len(words) <= 16):
                continue
            if NOISE_RE.search(l):
                continue
            s = 0.0
            why = []
            if re.search(r"\b(jamais|toujours|rien|personne|que|ne|sans|plus|trop)\b", l.lower()):
                s += 1.0
                why.append("formulation forte")
            if re.search(r"[;:!?]", l):
                s += 0.4
            if re.search(r"\b(je|me|moi|mon|ma|mes|nous|notre)\b", l.lower()):
                s += 0.6
                why.append("voix du poète")
            if re.search(r"\b(il|elle|on|tout|tous|chaque|rien|personne)\b", l.lower()):
                s += 0.6
                why.append("portée générale")
            if len(re.findall(r"\b[A-ZÀ-Ÿ][a-zà-ÿ]+\b", l)) > 1:
                s -= 0.8
            if any(w.lower() in ARCHAIC for w in words):
                s -= 3.0
            s += 1.0  # bonus de brièveté versée
            out.append({"text": l, "locator": locator, "unit_kind": "verse",
                        "score": round(s, 2), "why": why, "offset": text.find(l)})
    out.sort(key=lambda c: -c["score"])
    return out[:max_verses]


def is_reference_work(src: dict) -> bool:
    """Dictionnaires, lexiques, glossaires : leurs phrases sont des définitions."""
    blob = ((src.get("title") or "") + " " + (src.get("subjects") or "")).lower()
    return bool(re.search(r"dictionnaire|lexique|glossaire|vocabulaire|encyclop[ée]die|"
                          r"thesaurus|concordance|grammar|grammaire|prononciation", blob))


def is_poetry(src: dict, text: str) -> bool:
    """La poésie se reconnaît à ses sujets, ou à une densité de lignes sans ponctuation."""
    subjects = (src.get("subjects") or "").lower()
    if any(k in subjects for k in ("poetry", "poems", "poésies", "poeme", "verses")):
        return True
    title = (src.get("title") or "").lower()
    if re.search(r"po[èe]m|po[ée]sie|vers|odes?|sonnet|él[ée]gie|ballade|fable|canzon|"
                 r"romance|chanson| Complaintes|imagination poetique", title):
        return True
    return False


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(ROOT / "sources" / "manifest.json"))
    ap.add_argument("--out", required=True)
    ap.add_argument("--max-per-book", type=int, default=40)
    ap.add_argument("--min-score", type=float, default=2.0)
    ap.add_argument("--limit", type=int, default=0)
    ap.add_argument("--verses", action="store_true", help="extraire aussi les vers")
    ap.add_argument("--max-verses", type=int, default=60)
    args = ap.parse_args()

    manifest = json.loads(Path(args.manifest).read_text(encoding="utf-8"))
    sources = manifest["sources"]
    if args.limit:
        sources = sources[:args.limit]
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    total = 0
    with out.open("w", encoding="utf-8") as fh:
        for src in sources:
            path = ROOT / src["file"]
            if not path.exists():
                continue
            raw_text = path.read_text(encoding="utf-8")
            # Une pièce de théâtre est traitée par extract_plays.py : on n'y touche pas ici,
            # sinon les répliques reviendraient comme de la prose sans locuteur.
            is_play = bool(re.search(r"^ACTE\b", raw_text, re.M)) and "PERSONNAGE" in raw_text[:20000].upper()
            if is_play:
                continue
            # La poésie et les ouvrages de référence ne donnent pas de citations en prose :
            # les vers sont recoupés par Gutenberg et les définitions de dictionnaire ne
            # sont pas des phrases citables.
            if is_poetry(src, raw_text) or is_reference_work(src):
                continue
            try:
                cands = extract_file(path, src["slug"], src, args.max_per_book, args.min_score)
                if args.verses and is_poetry(src, raw_text):
                    verses = extract_verses(raw_text, "", src, args.max_verses)
                    cands.extend(verses)
            except Exception as exc:  # noqa: BLE001
                print("  ! %s : %s" % (src["slug"], exc))
                continue
            for i, c in enumerate(cands):
                c["source_slug"] = src["slug"]
                c["source_sha256"] = src["sha256"]
                fh.write(json.dumps(c, ensure_ascii=False) + "\n")
                total += 1
    print("candidates brutes :", total)


if __name__ == "__main__":
    main()
