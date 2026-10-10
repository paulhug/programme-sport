"""Récolte en lot (EDITORIAL-2027 §12) : une source → ses candidats numérotés → le curateur choisit → les entrées sont
construites et **prouvées sur la source même dont elles viennent**, sans enquête au cas par cas.

    python3 -I tools/editorial/harvest.py wq en "Mark Twain"                 # citations d'une page Wikiquote
    python3 -I tools/editorial/harvest.py ws fr "Les Caractères/Chapitre 11"  # paragraphes d'une page Wikisource
    python3 -I tools/editorial/harvest.py gut 2591                           # paragraphes d'un livre Gutenberg (miroir PGLAF)
    python3 -I tools/editorial/harvest.py url https://archive.org/…_djvu.txt # fichier du registre sources.json
      options : --min 25 --max 260 --grep REGEX --section REGEX --all (montre aussi doublons et sections douteuses)

Chaque candidat est affiché avec ses signaux : `=id` déjà au corpus, `M:motif n` motif saturé (themes.py), `~0.55 id` voisin
proche, `?` section douteuse de Wikiquote (jamais une preuve). La numérotation ne dépend que de la source (révision en
cache) : elle reste la même entre l'affichage et l'écriture.

    from harvest import Batch
    b = Batch("humour-3.jsonl", "Humour, troisième vague.", ("wq", "en", "Mark Twain"), a="Mark Twain", geo="US")
    b.pick(12, "twain-slug", "Traduction française", "HUMOR", "FUNNY IRONIC", "argent", y=1894)
    b.write()

`pick` reprend l'original de la source (ou un passage plus court donné en `o=`), déduit la référence (`src`) de la section
et de la référence Wikiquote, la fiabilité (référence précise → SOURCED, « as quoted in » → ATTRIBUTED) et la preuve.
Un texte français de la source devient `t` tel quel. Chaque lot est consigné dans `harvested.jsonl` (source, révision,
candidats, retenus, écartés) : le rendement de chaque source reste mesurable.
"""
import datetime
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import build  # noqa: E402
import themes  # noqa: E402
import wikiquote as wq  # noqa: E402
import wikisource as ws  # noqa: E402

LOG = os.path.join(HERE, "harvested.jsonl")
_HEADING = re.compile(r"^(?:chapter|chapitre|book|livre|part|partie|section|canto|chant|act|acte|scene|scène)\b|^[IVXLC]+\.?$|^\d+\.?$", re.I)
# Notes éditoriales de Wikiquote prises pour des citations (« Citation choisie pour le… »).
_NOTE = re.compile(r"^Citation choisie pour|^Quote of the Day|^\(?Note\b", re.I)
# Rubriques qui ne nomment pas un personnage.
_GENERIC = re.compile(r"^(quotes?|dialogues?|taglines?|cast|about|see also|external links|seasons?|episodes?|series|citations?|répliques?|"
                      r"mots d'acteurs|dialogue|misc|other|general|narration|opening|closing|trailer|\d)", re.I)
_SECONDHAND = re.compile(r"as quoted|quoted in|reported|attributed|cited in|according to|as told|cité par|rapporté|attribué|selon ", re.I)


def _clean(s):
    return re.sub(r"\s+", " ", s).strip()


def _book_items(text):
    """Paragraphes d'un livre (lignes repliées), avec la dernière rubrique vue (chapitre, livre, numéro)."""
    start = re.search(r"\*\*\* ?START OF (?:THE|THIS) PROJECT GUTENBERG[^\n]*\n", text)
    end = re.search(r"\*\*\* ?END OF (?:THE|THIS) PROJECT GUTENBERG", text)
    body = text[start.end() if start else 0:end.start() if end else len(text)]
    items, section = [], ""
    for para in re.split(r"\n\s*\n", body):
        p = _clean(para)
        if not p:
            continue
        if len(p) < 70 and (_HEADING.search(p) or (p.upper() == p and re.search(r"[A-Z]", p))):
            section = p[:80]
            continue
        items.append({"text": p, "section": section, "cite": "", "doubtful": False})
    return items


def source_items(kind, *args):
    """(description de la source, preuve, items) ; items : [{"text", "section", "cite", "doubtful"}] dans l'ordre de la source."""
    if kind == "wq":
        wiki, page = args
        p, items = wq.quotes(wiki, page)
        for it in items:
            # « (de) Nichts gibt… » : l'indication de langue de Wikiquote n'est pas du texte.
            it["text"] = re.sub(r"^\([a-z]{2,3}\)\s*", "", it["text"])
        return {"kind": kind, "wiki": wiki, "page": p["title"], "revid": p["revid"]}, build.wq_proof(wiki, page), items
    if kind == "ws":
        wiki, page = args
        p = ws.parse(wiki, page=page)
        items = [{"text": _clean(x), "section": "", "cite": "", "doubtful": False} for x in p["text"].split("\n") if _clean(x)]
        return {"kind": kind, "wiki": wiki, "page": p["title"], "revid": p["revid"]}, build.ws_proof(wiki, page), items
    if kind in ("gut", "url"):
        p = ws.gutenberg(int(args[0])) if kind == "gut" else ws.fetch_url(args[0])
        lang = args[1] if len(args) > 1 else "en"
        return {"kind": kind, "url": p["url"]}, build.web_proof(p["url"], lang), _book_items(p["text"])
    raise ValueError(kind)


def show(kind, *args, lo=25, hi=260, grep=None, section=None, show_all=False, index=None, start=0, limit=None):
    desc, _, items = source_items(kind, *args)
    index = index or themes.Index()
    texts = build.existing_texts()
    g = re.compile(grep, re.I) if grep else None
    sec = re.compile(section, re.I) if section else None
    print(desc, len(items), "items")
    shown, last_sec, last_cite = 0, None, None
    for n, it in enumerate(items):
        if n < start or (limit and shown >= limit):
            continue
        t = it["text"]
        if not show_all and (it["doubtful"] or not lo <= len(t) <= hi or _NOTE.search(t)):
            continue
        if g and not g.search(t) or sec and not sec.search(it["section"]):
            continue
        k = build._key(t)
        dup = next((i for x, i in texts.items() if len(k) >= 12 and (k in x or x in k)), None)
        if dup and not show_all:
            continue
        flags = []
        if dup:
            flags.append(f"={dup}")
        if it["doubtful"]:
            flags.append("?")
        flags += [f"M:{m} {c}" for m, c, _ in index.saturated(t, t)]
        nb = index.neighbours(t, k=1, floor=0.45)
        if nb:
            flags.append(f"~{nb[0][0]} {nb[0][1]}")
        # Rubrique imprimée quand elle change, référence quand elle diffère de celle du candidat précédent : la liste reste courte.
        if it["section"] != last_sec:
            last_sec = it["section"]
            print(f"§ {it['section'][:70]}")
        cite = f" ↳ {it['cite'][:110]}" if it["cite"] and it["cite"] != last_cite else ""
        last_cite = it["cite"]
        print(f"{n:4d} {t}{cite}" + (f"   ‹{' · '.join(flags)}›" if flags else ""))
        shown += 1
    print(f"— {shown} candidats affichés")


class Batch:
    """Un lot tiré d'une source : `pick` par numéro de candidat, `write` vérifie tout et écrit (via build.Shard)."""

    def __init__(self, shard, header, source, **defaults):
        self.source = source
        self.desc, self.proof, self.items = source_items(*source)
        self.shard = shard if isinstance(shard, build.Shard) else build.Shard(shard, header)
        self.defaults = defaults
        self.picked = 0
        self.skipped = []

    def pick(self, n, id, t, cat, tone, tag="", o=None, motif_ok=False, lines=None, **over):
        """`lines` : plusieurs lignes consécutives d'un dialogue (numéros), jointes telles qu'elles se suivent sur la page ;
        `None` dans la liste marque une coupe (« […] »). La preuve lit alors la page entière."""
        it = self.items[n]
        if lines:
            o = " ".join("[…]" if x is None else self.items[x]["text"] for x in lines)
        e = {**self.defaults, **over}
        lang = e.get("l") or (self.proof.get("lang") if self.source[0] in ("gut", "url") else self.source[1])
        text = o or it["text"]
        speaker = re.match(r"^([A-Z][\w.'’ -]{1,40}?)\s*:\s+(.+)$", text)
        if speaker and not o and e.get("k") == "FICTION_QUOTE":
            e.setdefault("c", speaker.group(1).strip())
            text = speaker.group(2)
        last = it["section"].split(" / ")[-1].strip()
        if e.get("k") == "FICTION_QUOTE" and "c" not in e and last and not _GENERIC.search(last):
            # Wikiquote range souvent les répliques par personnage : « Mots d'acteurs / Raoul Volfoni », « Kim Kitsuragi ».
            e["c"] = last
        if lang == "fr":
            e["t"] = t or text
        else:
            e["t"], e["o"] = t, text
            e.setdefault("tr", "Programme Sport")
        e.update(id=id, l=lang, cat=cat.split() if isinstance(cat, str) else list(cat),
                 tone=tone.split() if isinstance(tone, str) else list(tone),
                 tag=[x.strip() for x in tag.split(",") if x.strip()] if isinstance(tag, str) else list(tag))
        e.setdefault("k", "REAL_QUOTE")
        if "y" not in e:
            # Année du propos : une date complète dans la référence (« 4 janvier 1894 »), sinon l'année de l'œuvre.
            m = re.search(r"\b\d{1,2}(?:er)? (?:janvier|février|mars|avril|mai|juin|juillet|août|septembre|octobre|novembre|décembre|"
                          r"January|February|March|April|May|June|July|August|September|October|November|December) (\d{4})", it["cite"])
            e["y"] = int(m.group(1)) if m else (e.get("w") or {}).get("year")
        e.setdefault("use", "SHORT_EXCERPT")
        if "src" not in e and e["k"] != "FICTION_QUOTE":
            ref = it["cite"] or ""
            e["src"] = _clean(ref)[:200] or None
        if "r" not in e:
            if self.source[0] == "wq" and e["k"] == "REAL_QUOTE":
                e["r"] = "SOURCED" if it["cite"] and not _SECONDHAND.search(it["cite"]) else "ATTRIBUTED"
            else:
                e["r"] = "SOURCED"
        proof = dict(self.proof, field="t" if lang == "fr" else "o")
        if self.source[0] == "wq" and (lines or (o and (ws.ELISION.search(o) or ws.match_level(it["text"], o) is None))):
            # Réplique et réponse rangées en deux endroits de la page (citation, puis sa note) : la page entière fait foi.
            proof["allow_page"] = True
        if self.shard.add({k: v for k, v in e.items() if v is not None}, proof=proof, strict=False, motif_ok=motif_ok):
            self.picked += 1
        else:
            self.skipped.append(id)
        return self

    def write(self):
        self.shard.write()
        with open(LOG, "a", encoding="utf-8") as f:
            f.write(json.dumps({**self.desc, "date": datetime.date.today().isoformat(), "shard": self.shard.name,
                                "items": len(self.items), "picked": self.picked, "skipped": len(self.skipped)},
                               ensure_ascii=False, separators=(",", ":")) + "\n")
        return self


def main(argv):
    opts = {"--min": 25, "--max": 260, "--grep": None, "--section": None, "--from": 0, "--limit": 0}
    args, i = [], 0
    while i < len(argv):
        if argv[i] in opts:
            opts[argv[i]] = argv[i + 1]
            i += 2
        else:
            args.append(argv[i])
            i += 1
    show_all = "--all" in args
    args = [a for a in args if a != "--all"]
    show(args[0], *args[1:], lo=int(opts["--min"]), hi=int(opts["--max"]), grep=opts["--grep"], section=opts["--section"],
         show_all=show_all, start=int(opts["--from"]), limit=int(opts["--limit"]) or None)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
