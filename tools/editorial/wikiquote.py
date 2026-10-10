"""Wikiquote comme transcription **secondaire** (registre `sources.json`) : trouver une réplique ou un propos,
la section où il figure et la référence que Wikiquote lui donne.

Une page Wikiquote range chaque citation dans une liste : `<ul><li>citation<ul><li>référence</li></ul></li></ul>`,
sous des titres de section (œuvre, année, saison, épisode). Les sections « Disputed », « Misattributed »,
« Attributed », « Quotes about » ne vérifient jamais une attribution : elles servent à la rétrograder.

    python3 -I tools/editorial/wikiquote.py <wiki> <page> [motif]   # liste les citations (ou celles qui contiennent le motif)
"""
import os
import re
import sys
from html.parser import HTMLParser

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import wikisource as ws  # noqa: E402

# Sections qui ne prouvent rien : propos contestés, attribués sans source, citations *sur* la personne, liens.
DOUBTFUL = re.compile(r"disputed|misattribut|attributed|unsourced|quotes? about|about |said about|external links|see also|"
                      r"contest|apocryph|faussement|attribuées|douteuses|à propos|sur |citations sur|"
                      r"zugeschrieben|falsch|umstritten|über ", re.I)


class _Items(HTMLParser):
    SKIP_CLASSES = ws._Text.SKIP_CLASSES + ("toc", "mw-heading-editsection", "thumb", "thumbcaption", "infobox", "navbox", "metadata")

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.items, self.section, self.ul, self.skip = [], ["", "", ""], 0, []
        self.cur = None      # citation en cours (li de premier niveau)
        self.heading = None  # niveau du titre en cours
        self.buf = []
        self.last_cit = None   # dernière citation au format fr.wikiquote (<div class="citation">)
        self.cit_depth = 0     # profondeur d'imbrication dans cette div
        self.ref_mode = False  # la liste qui suit une citation porte sa référence (<div class="ref">)

    def handle_starttag(self, tag, attrs):
        if tag in ws._Text.VOID:
            return
        cls = (dict(attrs).get("class") or "").split()
        style = (dict(attrs).get("style") or "").replace(" ", "").lower()
        self.skip.append(tag in ("style", "script", "sup", "figure") or any(c in self.SKIP_CLASSES for c in cls) or "display:none" in style
                         or (self.skip[-1] if self.skip else False))
        if self.cit_depth:
            self.cit_depth += 1
        if tag == "div" and "citation" in cls and self.ul == 0 and not self.skip[-1]:
            # fr.wikiquote : la citation est une div, sa référence la liste qui suit.
            self.last_cit = {"section": " / ".join(s for s in self.section if s), "text": [], "cite": []}
            self.items.append(self.last_cit)
            self.cit_depth = 1
            return
        if tag == "div" and "ref" in cls and self.cur is not None and self.last_cit is not None and not "".join(self.cur["text"]).strip():
            self.items.remove(self.cur)
            self.cur, self.ref_mode = self.last_cit, True
            self.cur["cite"].append("")
            return
        if tag in ("h2", "h3", "h4"):
            self.heading, self.buf = int(tag[1]), []
        elif tag in ("ul", "dl"):
            self.ul += 1
        elif tag in ("li", "dd") and not self.skip[-1]:
            # Une ligne de dialogue (<dl><dd><b>Personnage</b> : réplique</dd>) est une citation comme une autre.
            if self.ul == 1:
                self.cur = {"section": " / ".join(s for s in self.section if s), "text": [], "cite": []}
                self.items.append(self.cur)
            elif self.cur is not None:
                self.cur["cite"].append("")

    def handle_endtag(self, tag):
        if tag in ws._Text.VOID:
            return
        if self.skip:
            self.skip.pop()
        if self.cit_depth:
            self.cit_depth -= 1
        if tag in ("h2", "h3", "h4") and self.heading:
            t = re.sub(r"\s+", " ", "".join(self.buf)).replace("[edit]", "").replace("[modifier]", "").strip()
            lvl = self.heading - 2
            self.section = self.section[:lvl] + [t] + [""] * (2 - lvl)
            self.heading = None
        elif tag in ("ul", "dl"):
            self.ul -= 1
            if self.ul == 0:
                self.cur, self.ref_mode = None, False

    def handle_data(self, data):
        if self.skip and self.skip[-1]:
            return
        if self.heading:
            self.buf.append(data)
        elif self.cit_depth and self.last_cit is not None:
            self.last_cit["text"].append(data)
        elif self.ref_mode and self.cur is not None:
            self.cur["cite"][-1] += data
        elif self.cur is not None:
            if self.ul == 1:
                self.cur["text"].append(data)
            elif self.cur["cite"]:
                self.cur["cite"][-1] += data


def quotes(wiki, page):
    """Citations de la page : [{"section", "text", "cite", "doubtful"}], plus la révision lue."""
    p = ws.parse(wiki, page=page, project="wikiquote")
    parser = _Items()
    parser.feed(p["html"])
    out = []
    for it in parser.items:
        text = re.sub(r"\s+", " ", "".join(it["text"])).strip()
        if not text:
            continue
        cite = " | ".join(re.sub(r"\s+", " ", c).strip() for c in it["cite"] if c.strip())
        out.append({"section": it["section"], "text": text, "cite": cite, "doubtful": bool(DOUBTFUL.search(it["section"]))})
    return p, out


def find(wiki, page, needle, latin=False):
    """Meilleure correspondance de [needle] dans une citation de la page : (niveau, citation, révision) ou (None, None, révision).
    Une correspondance trouvée seulement dans une section douteuse est rendue avec `doubtful: True`."""
    p, items = quotes(wiki, page)
    best = (None, None)
    for it in items:
        lv = ws.match_level(it["text"], needle, latin=latin)
        if lv and (best[0] is None or ws._RANK[lv] > ws._RANK[best[0]] or (best[1]["doubtful"] and not it["doubtful"])):
            best = (lv, it)
    if best[0] is None:
        # Dialogues de films : la réplique peut être répartie sur plusieurs lignes ; on lit alors la page entière.
        lv = ws.match_level(p["text"], needle, latin=latin)
        if lv:
            best = (lv, {"section": "", "text": "", "cite": "", "doubtful": False, "page_only": True})
    return best[0], best[1], p


if __name__ == "__main__":
    # Usage : wikiquote.py <wiki> <page> [motif] [--max N] [--all] — citations courtes, sections douteuses masquées sauf --all.
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    maxlen = int(sys.argv[sys.argv.index("--max") + 1]) if "--max" in sys.argv else 280
    if "--max" in sys.argv:
        args.remove(str(maxlen))
    p, items = quotes(args[0], args[1])
    pat = ws.normalize(args[2]).lower() if len(args) > 2 else None
    print(p["title"], p["revid"], len(items), "citations")
    for it in items:
        if pat and pat not in ws.normalize(it["text"]).lower():
            continue
        if not pat and (len(it["text"]) > maxlen or (it["doubtful"] and "--all" not in sys.argv)):
            continue
        flag = "?" if it["doubtful"] else " "
        print(f"{flag}[{it['section'][:40]}] {it['text']}" + (f" ↳ {it['cite'][:150]}" if it["cite"] else ""))
