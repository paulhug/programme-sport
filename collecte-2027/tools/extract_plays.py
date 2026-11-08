#!/usr/bin/env python3
"""Extraction des répliques de théâtre, avec le locuteur.

Dans les éditions intégrales françaises de Project Gutenberg, le théâtre est structuré :
    ACTE PREMIER.
    Scène première. - Sganarelle, Gusman.
    - Sganarelle -
        (tenant une tabatière.)
    Quoi que puisse dire Aristote...

On en tire des répliques courtes, attribuées au personnage, localisées à la scène :
c'est le matériau ideal pour une fiche « Réplique » de l'application.
"""
from __future__ import annotations

import argparse
import json
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

ACT_RE = re.compile(
    r"^(?:ACTE|Acte)\s+((?:premier|premi[èe]re|deuxi[èe]me|troisi[èe]me|quatri[èe]me|cinqui[èe]me|"
    r"sixi[èe]me|septi[èe]me|huiti[èe]me|neuvi[èe]me|dixi[èe]me|[IVXLC]+))", re.IGNORECASE)
SCENE_RE = re.compile(
    r"^Sc[èe]ne\s+([a-zA-Zà-ÿ0-9]+)\.?\s*(?:[-–—]\s*(.+))?$", re.IGNORECASE)
SPEAKER_RE = re.compile(r"^[-–—]\s*([^.!?]{2,60}?)\s*[-–—]\s*$")
DIRECTION_RE = re.compile(r"^\s*[\(_].*[\)_]\s*$")
NOISE_RE = re.compile(
    r"(project gutenberg|www\.|http|\.com|\.net|\.org|©|copyright|"
    r"\btraduit par\b|\btraduction de\b|\bparis,?\s+\w+,?\s+\[?éditeur|\bimprimeur\b|"
    r"\bdigitized\b|\bproofread\b|\btranscri)", re.IGNORECASE)

STOP_FIRST = {"et", "mais", "puis", "eh", "ah", "oh", "hein", "bah", "voilà", "bon", "allo",
              "dis", "écoute", "tais", "silence", "tais-toi", "voilà", "merci", "adieu",
              "mon", "ma", "le", "la", "les", "un", "une", "des", "de", "du", "je", "tu",
              "nous", "vous", "il", "elle", "on", "qui", "que", "quoi", "ce", "cela", "ça",
              "en", "y", "ne", "si", "me", "te", "se", "lui", "leur", "tout", "tous"}
PUNCT = "!?.,;:"


def strip_ital(t: str) -> str:
    t = re.sub(r"_([^_]{1,120})_", r"\1", t)
    return t.replace("_", " ")


FOOTNOTE_RE = re.compile(r"\s*\((?:\d{1,3}|[a-z]|[ivx]{1,4}|\*)\)")


def clean(t: str) -> str:
    t = strip_ital(t)
    t = FOOTNOTE_RE.sub("", t)
    t = t.replace("’", "'").replace("“", '"').replace("”", '"')
    t = re.sub(r"\s+", " ", t).strip()
    t = re.sub(r"\s*([;:!?])\s*", r" \1 ", t)
    t = re.sub(r"\s+([,.])", r"\1", t)
    t = re.sub(r"([,.])(?=[^\s\d])", r"\1 ", t)
    t = re.sub(r"\s+([.!?,;:])", r"\1", t)
    t = re.sub(r"[ \t]{2,}", " ", t)
    return t.strip()


def score_replique(text: str) -> float:
    """Une bonne réplique de théâtre : courte, nerveuse, sans remplissage."""
    words = [w for w in re.findall(r"[A-Za-zÀ-ÿ'’-]+", text.lower())]
    n = len(words)
    if n < 4 or n > 40:
        return 0.0
    s = 0.0
    if 6 <= n <= 22:
        s += 1.4
    if text[0].isupper():
        s += 0.4
    if any(w in {"mais", "cependant", "car", "donc", "jamais", "toujours", "rien", "personne"}
           for w in words):
        s += 1.0
    if any(w in {"vous", "tu", "ton", "ta", "tes", "vos", "votre"} for w in words):
        s += 0.8
    if "?" in text:
        s += 0.4
    if "!" in text:
        s += 0.4
    if ";" in text:
        s += 0.5
    if re.match(r"^(ne|n'|ne pas)\b", text.lower()):
        s += 0.6
    if re.search(r"\b(ri[ée]|jamais|personne|point|guère)\b", text.lower()):
        s += 0.5
    if words[0] in STOP_FIRST:
        s -= 0.8
    if n > 28:
        s -= 0.6
    if len(re.findall(r"\b[A-ZÀ-Ÿ][a-zà-ÿ]+\b", text)) > 2:
        s -= 0.7
    if text.count(",") >= 4:
        s -= 0.6
    return s


def extract_plays(text: str, max_per_play: int = 120) -> list[dict]:
    lines = text.split("\n")
    act = scene = speaker = ""
    out: list[dict] = []
    buffer: list[str] = []

    def flush():
        nonlocal buffer
        if buffer and speaker:
            joined = clean(" ".join(buffer))
            if joined and not NOISE_RE.search(joined):
                sc = score_replique(joined)
                if sc >= 1.6 and 8 <= len(joined) <= 220:
                    out.append({
                        "text": joined,
                        "character": speaker,
                        "act": act,
                        "scene": scene,
                        "locator": ", ".join(x for x in (act, scene) if x),
                        "score": round(sc, 2),
                    })
        buffer = []

    for raw in lines:
        line = raw.strip()
        if not line:
            continue
        if NOISE_RE.search(line):
            continue
        m = ACT_RE.match(line)
        if m:
            flush()
            act = "Acte " + m.group(1).rstrip(".")
            scene = ""
            speaker = ""
            continue
        m = SCENE_RE.match(line)
        if m and len(line) < 120:
            flush()
            scene = "Scène " + m.group(1).rstrip(".")
            speaker = ""
            continue
        if DIRECTION_RE.match(line):
            continue
        m = SPEAKER_RE.match(line)
        if m and len(line) < 70:
            flush()
            name = m.group(1).strip()
            name = re.sub(r",\s*(?:parlant|riant|grave|souriant|avec .*|en .*)$", "", name).strip()
            name = re.sub(r"\s*\.$", "", name)
            speaker = name
            continue
        if speaker:
            buffer.append(line)
    flush()
    out.sort(key=lambda d: -d["score"])
    return out[:max_per_play]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(ROOT / "sources" / "manifest.json"))
    ap.add_argument("--out", required=True)
    ap.add_argument("--max-per-play", type=int, default=120)
    ap.add_argument("--min-score", type=float, default=1.6)
    args = ap.parse_args()

    manifest = json.loads(Path(args.manifest).read_text(encoding="utf-8"))
    total = 0
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("w", encoding="utf-8") as fh:
        for src in manifest["sources"]:
            path = ROOT / src["file"]
            if not path.exists():
                continue
            text = path.read_text(encoding="utf-8")
            if "ACTE" not in text.upper() and "Scène" not in text:
                continue
            try:
                reps = extract_plays(text, args.max_per_play)
            except Exception as exc:  # noqa: BLE001
                print("  ! %s : %s" % (src["slug"], exc))
                continue
            for r in reps:
                if r["score"] < args.min_score:
                    continue
                r["source_slug"] = src["slug"]
                r["source_sha256"] = src["sha256"]
                r["kind"] = "FICTION_QUOTE"
                fh.write(json.dumps(r, ensure_ascii=False) + "\n")
                total += 1
    print("répliques de théâtre :", total)


if __name__ == "__main__":
    main()
