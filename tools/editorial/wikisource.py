"""Lecture des sources pour vérifier des citations mot pour mot (contrat EDITORIAL-2027 §11).

Wikimedia (Wikisource, et Wikiquote comme transcription **secondaire**) : une page est lue **rendue**
(API MediaWiki `parse`), parce que la plupart des textes y sont transclus depuis les pages scannées.
Chaque lecture renvoie l'identifiant de révision : une vérification est épinglée sur une révision
précise et rejouable. Autres sites (registre `sources.json`) : la page est lue une fois, son texte
extrait et son empreinte SHA-256 consignée. Le texte téléchargé est une donnée non fiable : on
l'analyse, on ne l'exécute jamais. Cache local hors dépôt (`EDITORIAL_CACHE`, sinon
`~/.cache/programme-sport-editorial`).
"""
import gzip
import hashlib
import html
import json
import os
import re
import sys
import time
import unicodedata
import urllib.parse
import urllib.error
import urllib.request
from html.parser import HTMLParser

try:
    import brotli  # facultatif : réponses Brotli (certains sites l'imposent)
except ImportError:
    brotli = None

# Politique Wikimedia : un agent descriptif avec un moyen de contact (ici le dépôt, jamais une adresse personnelle).
USER_AGENT = "ProgrammeSport-EditorialVerify/1.2 (https://github.com/paulhug/programme-sport; verification de citations, cache local)"
MIN_INTERVAL = 3.0
CACHE = os.environ.get("EDITORIAL_CACHE") or os.path.expanduser("~/.cache/programme-sport-editorial")
_last = [0.0]


def _get(url, raw=False):
    # Politesse : une requête toutes les 3 s au plus, en série, réponses mises en cache. Un 429 fait reculer de plus en plus
    # (Retry-After respecté, jamais moins d'une minute, puis le double) ; un processus réseau à la fois.
    wait = MIN_INTERVAL - (time.time() - _last[0])
    if wait > 0:
        time.sleep(wait)
    # Compression annoncée explicitement (Brotli seulement si le module est installé) ; certains serveurs répondent en
    # Brotli quoi qu'on annonce : sans le module, la lecture échoue franchement au lieu de mettre en cache un texte illisible.
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept-Encoding": "gzip, br" if brotli else "gzip"})
    backoff = 60
    for attempt in range(6):
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                _last[0] = time.time()
                body = r.read()
                enc = (r.headers.get("Content-Encoding") or "identity").lower()
                if enc == "gzip":
                    body = gzip.decompress(body)
                elif enc == "br" and brotli:
                    body = brotli.decompress(body)
                elif enc not in ("identity", ""):
                    raise ValueError(f"encodage de réponse non pris en charge : {enc} ({url})")
                if raw:
                    return body, r.headers.get_content_charset()
                return body.decode("utf-8")
        except urllib.error.HTTPError as e:
            _last[0] = time.time()
            if e.code != 429 or attempt == 5:
                raise
            time.sleep(max(backoff, int(e.headers.get("Retry-After") or 0)))
            backoff *= 2
        except OSError:
            if attempt == 5:
                raise
            time.sleep(5 * (attempt + 1))


def host(wiki, project="wikisource"):
    return f"{wiki}.{project}.org"


def parse(wiki, page=None, oldid=None, project="wikisource"):
    """Page rendue : {"title", "revid", "text"} ; `oldid` épingle une révision. `project` : wikisource ou wikiquote."""
    assert (page is None) != (oldid is None)
    key = f"{wiki}|{page or ''}|{oldid or ''}" if project == "wikisource" else f"{project}:{wiki}|{page or ''}|{oldid or ''}"
    path = os.path.join(CACHE, wiki if project == "wikisource" else f"{project}-{wiki}", hashlib.sha1(key.encode()).hexdigest() + ".json")
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    q = {"action": "parse", "prop": "text|revid", "format": "json", "formatversion": "2", "redirects": "1"}
    if oldid is not None:
        q["oldid"] = str(oldid)
    else:
        q["page"] = page
    data = json.loads(_get(f"https://{host(wiki, project)}/w/api.php?" + urllib.parse.urlencode(q)))
    if "error" in data:
        raise LookupError(f"{project}:{wiki}:{page or oldid} : {data['error'].get('info')}")
    p = data["parse"]
    out = {"title": p["title"], "revid": p["revid"], "text": to_text(p["text"]), "html": p["text"]}
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False)
    if oldid is None:
        # La même révision, retrouvable par son identifiant.
        pkey = f"{wiki}||{p['revid']}" if project == "wikisource" else f"{project}:{wiki}||{p['revid']}"
        pinned = os.path.dirname(path) + "/" + hashlib.sha1(pkey.encode()).hexdigest() + ".json"
        with open(pinned, "w", encoding="utf-8") as f:
            json.dump(out, f, ensure_ascii=False)
    return out


def subpages(wiki, prefix, project="wikisource"):
    """Titres des sous-pages de [prefix] (espace principal), dans l'ordre alphabétique."""
    titles, cont = [], {}
    while True:
        q = {"action": "query", "list": "allpages", "apprefix": prefix.rstrip("/") + "/", "apnamespace": "0", "aplimit": "500",
             "format": "json", "formatversion": "2", **cont}
        data = json.loads(_get(f"https://{host(wiki, project)}/w/api.php?" + urllib.parse.urlencode(q)))
        titles += [p["title"] for p in data["query"]["allpages"]]
        if "continue" not in data:
            return titles
        cont = {"apcontinue": data["continue"]["apcontinue"]}


def search(wiki, query, limit=10, project="wikisource"):
    """Titres de pages dont le titre correspond (recherche plein texte de MediaWiki, espace principal)."""
    q = {"action": "query", "list": "search", "srsearch": query, "srnamespace": "0", "srlimit": str(limit),
         "format": "json", "formatversion": "2"}
    data = json.loads(_get(f"https://{host(wiki, project)}/w/api.php?" + urllib.parse.urlencode(q)))
    if "error" in data:
        raise LookupError(data["error"].get("info"))
    return [r["title"] for r in data["query"]["search"]]


def prefix(wiki, start, limit=20, project="wikisource"):
    q = {"action": "query", "list": "prefixsearch", "pssearch": start, "psnamespace": "0", "pslimit": str(limit), "format": "json", "formatversion": "2"}
    data = json.loads(_get(f"https://{host(wiki, project)}/w/api.php?" + urllib.parse.urlencode(q)))
    return [r["title"] for r in data["query"]["prefixsearch"]]


class _Text(HTMLParser):
    # Notes de l'éditeur et en-têtes exclus : une note qui cite un autre auteur ne doit jamais « vérifier » une citation.
    SKIP_CLASSES = ("reference", "references", "reference-text", "headertemplate", "mw-editsection", "noprint", "ws-noexport", "pagenum", "ws-pagenum", "mw-references-wrap", "mw-cite-backlink")
    BLOCK = {"p", "div", "br", "li", "dd", "dt", "h1", "h2", "h3", "h4", "h5", "h6", "tr", "table", "blockquote", "poem"}
    VOID = {"br", "img", "hr", "meta", "link", "input", "wbr", "area", "col", "source"}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.out, self.stack = [], []

    def handle_starttag(self, tag, attrs):
        if tag in self.VOID:
            if tag == "br":
                self.out.append("\n")
            return
        a = dict(attrs)
        cls = a.get("class") or ""
        style = (a.get("style") or "").replace(" ", "").lower()
        # Texte caché : numéros de vers, répliques recopiées pour l'alignement, notes.
        skip = tag in ("style", "script", "sup") or any(c in cls.split() for c in self.SKIP_CLASSES) \
            or "visibility:hidden" in style or "display:none" in style
        self.stack.append(skip or (self.stack[-1] if self.stack else False))
        if tag in self.BLOCK:
            self.out.append("\n")

    def handle_endtag(self, tag):
        if tag in self.VOID:
            return
        if self.stack:
            self.stack.pop()
        if tag in self.BLOCK:
            self.out.append("\n")

    def handle_data(self, data):
        if not (self.stack and self.stack[-1]):
            self.out.append(data)


def to_text(markup):
    p = _Text()
    p.feed(markup)
    return html.unescape("".join(p.out))


_QUOTES = str.maketrans({"ſ": "s", "\ufeff": "", "À": "A", "É": "E", "È": "E", "Ê": "E", "Ç": "C", "Ô": "O", "Î": "I", "Â": "A", "Û": "U", "œ": "oe", "Œ": "Oe", "æ": "ae", "Æ": "Ae", "’": "'", "‘": "'", "ʼ": "'", "´": "'", "«": '"', "»": '"', "“": '"', "”": '"', "„": '"',
                         " ": " ", " ": " ", " ": " ", " ": " ", " ": " ", "–": "-", "—": "-", "…": "..."})


def normalize(s):
    """Normalisation typographique seulement : s long (ſ), apostrophes, guillemets, espaces, tirets, points de suspension.
    Les mots, l'orthographe, la ponctuation forte et la casse sont comparés tels quels ; seules les capitales accentuées sont
    ramenées à leur forme sans accent (convention typographique des éditions anciennes : « A chaque jour »). Le commentaire
    d'éditeur inséré entre 〈 〉 dans les textes chinois est retiré, comme les notes ailleurs et les appels de note
    « [2] » ou numéros de page « {44} » des textes bruts."""
    s = s.translate(_QUOTES)
    s = re.sub(r"〈[^〉]*〉", "", s)
    s = re.sub(r"\[\d{1,3}\]", "", s)  # appel de note d'un texte brut (« Aspère[2] »)
    s = re.sub(r"\{\d{1,4}\}", "", s)  # numéro de page d'une édition Gutenberg (« since the {44} reign »)
    s = s.replace("\u0640", "")  # tatwil arabe : allongement purement typographique
    s = re.sub(r"-\s*\n\s*", "", s)  # césure en fin de ligne dans les textes transclus
    s = re.sub(r'\s*"\s*', '"', s)
    s = re.sub(r"\s+([,;:!?.)])", r"\1", s)
    s = re.sub(r"\s+", " ", s)
    return s.strip()


_POINTS = re.compile(r"[\u064b-\u065f\u0670\u0591-\u05bd\u05bf\u05c1\u05c2\u05c4\u05c5\u05c7]")


def words(s):
    """Suite des mots (lettres et chiffres), casse ignorée : la ponctuation et les majuscules de début de vers ne comptent pas."""
    # Idéogrammes : un caractère par mot (l'écriture n'a pas d'espaces).
    # Voyelles facultatives de l'arabe (harakat) et de l'hébreu (niqqoud) : ignorées comme la casse.
    s = _POINTS.sub("", unicodedata.normalize("NFC", normalize(s)))
    return re.findall(r"[\u3400-\u9fff\uf900-\ufaff]|[^\W\d_\u3400-\u9fff\uf900-\ufaff]+|\d+", s.lower())


def contains(haystack, needle):
    return normalize(needle) in normalize(haystack)


# Mots où « oi » est correct en français moderne : jamais « modernisés » en « ai ».
_KEEP_OI = set("""moi toi soi quoi foi loi roi lois rois fois trois mois bois poids voix choix noix croix voie joie proie soie
oie foie voit doit soit croit boit droit froid endroit adroit exploit emploi effroi envoi convoi renvoi vois dois crois bois
voir avoir savoir pouvoir devoir vouloir recevoir valoir falloir mouvoir pleuvoir asseoir choir déchoir
gloire histoire victoire mémoire noire noir boire poire foire armoire boîte soir espoir miroir trottoir couloir
moins point loin soin coin besoin témoin oiseau poisson poison voisin choisir loisir plaisir moitié toile étoile poil
voici voilà doigt fois droits rois exploits endroits soins points""".split())


# Graphies anciennes isolées, mot pour mot (aucune règle générale) : « tems » s'écrit « temps » depuis 1835.
_OLD_WORDS = {"tems": "temps", "longtems": "longtemps", "printems": "printemps", "contretems": "contretemps",
              "sçay": "sais", "sçai": "sais", "sçavoir": "savoir"}


def _old_equiv(old, new):
    """Orthographe ancienne → moderne, règles étroites : « oi/oî » → « ai/aî » (connoître, étoit, foible) et pluriels
    « -ans/-ens » → « -ants/-ents » (enfans, momens). Rien d'autre."""
    if old == new:
        return True
    if _OLD_WORDS.get(old) == new:
        return True
    if old in _KEEP_OI:
        return False
    old = old.replace("oî", "oi\u0302")  # « paroître » : même règle sur « oî », le circonflexe suit
    new = new.replace("aî", "ai\u0302")
    for a in (old, old[:-1] + "ts" if old.endswith(("ans", "ens")) else old):
        if a == new or (a.replace("oi", "ai") == new and "oi" in a):
            return True
        # Les deux règles ensemble, et « oi » → « ai » sur une seule occurrence (« connoissoit » → « connaissait »).
        for i in [m.start() for m in re.finditer("oi", a)]:
            if a[:i] + "ai" + a[i + 2:] == new:
                return True
    return False


ELISION = re.compile(r"\s*\[(?:…|\.\.\.)\]\s*")
_RANK = {"lettres, espaces de la source manquants": 0, "mots, graphie latine": 1, "mots, orthographe modernisée": 1, "mots": 2, "exact": 3}

# Variantes graphiques chinoises courantes dans les éditions classiques (même caractère, autre forme).
_HAN_VARIANTS = str.maketrans({"爲": "為", "衞": "衛", "彊": "強", "敎": "教", "愼": "慎"})


def _latin(s):
    """Graphie latine : longues et brèves (ā, ă) ignorées, u/v et i/j confondus — conventions d'édition, pas des mots."""
    s = "".join(c for c in unicodedata.normalize("NFD", s) if not unicodedata.combining(c))
    return s.lower().replace("v", "u").replace("j", "i")


def _letters(s):
    return "".join(words(s))


def _letters_at_boundaries(haystack, letters):
    """Les lettres se suivent dans la source, et commencent et finissent sur des limites de mots : « fleur » ne vérifie
    pas « fleurs »."""
    ws_ = words(haystack)
    joined, bounds, pos = "", {0}, 0
    for w in ws_:
        pos += len(w)
        bounds.add(pos)
        joined += w
    start = joined.find(letters)
    while start >= 0:
        if start in bounds and start + len(letters) in bounds:
            return True
        start = joined.find(letters, start + 1)
    return False


def match_level(haystack, needle, latin=False):
    """« exact » (après normalisation typographique), « mots » (mêmes mots dans le même ordre, ponctuation et
    casse ignorées), « mots, orthographe modernisée » (règles de [_old_equiv]), ou None. Une coupure « […] »
    sépare des segments qui doivent tous se trouver, dans l'ordre ; le niveau est celui du plus faible."""
    if latin:
        lv = match_level(haystack, needle)
        if lv:
            return lv
        h2, n2 = _latin(haystack), _latin(needle)
        return "mots, graphie latine" if match_level(h2, n2) else None
    lv = _match_parts(haystack.translate(_HAN_VARIANTS), needle.translate(_HAN_VARIANTS))
    if lv:
        return lv
    # Dernier recours, dit comme tel : mêmes lettres dans le même ordre quand la transcription a perdu des espaces
    # (« τὸεὐδαιμόνως ») ; jamais pour un texte coupé « […] ».
    if not ELISION.search(needle) and len(_letters(needle)) >= 8 and _letters_at_boundaries(haystack.translate(_HAN_VARIANTS), _letters(needle)):
        return "lettres, espaces de la source manquants"
    return None


def _match_parts(haystack, needle):
    parts = [x for x in ELISION.split(needle) if words(x)]
    if len(parts) > 1 or (parts and parts[0] != needle):
        levels, cursor, hw = [], 0, words(haystack)
        for part in parts:
            lv = _match_one(haystack, part)
            if lv is None:
                return None
            # Ordre : chaque segment doit commencer après la fin du précédent, dans le même texte.
            pw = words(part)
            at = next((i for i in range(cursor, len(hw) - len(pw) + 1)
                       if all(_old_equiv(hw[i + k], pw[k]) for k in range(len(pw)))), None)
            if at is None:
                return None
            cursor = at + len(pw)
            levels.append(lv)
        return min(levels, key=_RANK.get)
    return _match_one(haystack, needle)


def _match_one(haystack, needle):
    if contains(haystack, needle):
        return "exact"
    n, h = words(needle), words(haystack)
    if not n:
        return None
    joined, target = " " + " ".join(h) + " ", " " + " ".join(n) + " "
    if target in joined:
        return "mots"
    first = [i for i, x in enumerate(h) if _old_equiv(x, n[0])]
    for i in first:
        if i + len(n) <= len(h) and all(_old_equiv(h[i + k], n[k]) for k in range(len(n))):
            return "mots, orthographe modernisée"
    return None


def around(haystack, needle, width=160):
    h, n = normalize(haystack), normalize(needle)
    i = h.find(n)
    return None if i < 0 else h[max(0, i - width): i + len(n) + width]


def fingerprint(text):
    """Empreinte du texte extrait de la source, tel quel (forme NFC) : elle change si la page change, jamais parce que
    la normalisation de l'outil évolue."""
    return hashlib.sha256(unicodedata.normalize("NFC", text).encode("utf-8")).hexdigest()


def fetch_url(url):
    """Page web ou texte brut hors Wikimedia (registre `sources.json`) : {"url", "text", "sha256", "fetched"}, en cache."""
    path = os.path.join(CACHE, "web", hashlib.sha1(url.encode()).hexdigest() + ".json")
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    body, charset = _get(url, raw=True)
    try:
        text = body.decode(charset or "utf-8")
    except UnicodeDecodeError:
        # Fichiers « -8 » de Gutenberg : Latin-1 sans déclaration de jeu de caractères.
        text = body.decode("cp1252", errors="replace")
    if "<html" in text[:2000].lower() or "<!doctype html" in text[:2000].lower():
        text = to_text(text)
    out = {"url": url, "text": text, "sha256": fingerprint(text), "fetched": time.strftime("%Y-%m-%d")}
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False)
    return out


def gutenberg(n):
    """Livre Gutenberg n° [n] sur le miroir officiel PGLAF : essaie les noms de fichier usuels (UTF-8, ASCII, Latin-1)."""
    base = f"https://gutenberg.pglaf.org/{'/'.join(str(n)[:-1]) or '0'}/{n}/{n}"
    last = None
    for suffix in ("-0.txt", ".txt", "-8.txt"):
        try:
            return fetch_url(base + suffix)
        except urllib.error.HTTPError as e:
            last = e
            if e.code != 404:
                raise
    raise LookupError(f"Gutenberg {n} : aucun fichier texte ({last})")


# Un mot de la source peut porter des voyelles facultatives (harakat, niqqoud) : elles restent dans le mot, et sont retirées
# du jeton comparé, comme dans `words`.
_TOKEN = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]|(?:[^\W\d_\u3400-\u9fff\uf900-\ufaff]|[\u064b-\u065f\u0670\u0591-\u05c7])+|\d+")


def _span_letters(h, toks, needle, latin):
    target = "".join(_latin(w) if latin else w for w in words(needle))
    joined, starts, ends = "", {}, {}
    for t, s, e in toks:
        starts[len(joined)] = s
        joined += _latin(t) if latin else t
        ends[len(joined)] = e
    i = joined.find(target) if len(target) >= 8 else -1
    while i >= 0:
        if i in starts and i + len(target) in ends:
            return h[starts[i]:ends[i + len(target)]]
        i = joined.find(target, i + 1)
    return None


def span(haystack, needle, latin=False):
    """Passage de la source qui a vérifié [needle] (texte normalisé, du premier au dernier mot retrouvé), ou None."""
    h = unicodedata.normalize("NFC", normalize(haystack.translate(_HAN_VARIANTS)))
    if not ELISION.search(needle) and normalize(needle.translate(_HAN_VARIANTS)) in h:
        return normalize(needle.translate(_HAN_VARIANTS))
    toks = [(_POINTS.sub("", m.group()).lower(), m.start(), m.end()) for m in _TOKEN.finditer(h)]
    toks = [t for t in toks if t[0]]
    hw = [_latin(t) if latin else t for t, _, _ in toks]
    parts = [x for x in ELISION.split(needle.translate(_HAN_VARIANTS)) if words(x)]
    start = end = None
    cursor = 0
    for part in parts:
        pw = [_latin(w) if latin else w for w in words(part)]
        at = next((i for i in range(cursor, len(hw) - len(pw) + 1) if all(_old_equiv(hw[i + k], pw[k]) for k in range(len(pw)))), None)
        if at is None:
            # Source aux vers collés (« loopholesLess ») : mêmes lettres, de limite de mot à limite de mot.
            return _span_letters(h, toks, needle, latin) if len(parts) == 1 else None
        start = toks[at][1] if start is None else start
        end = toks[at + len(pw) - 1][2]
        cursor = at + len(pw)
    if start is None:
        return None
    # Correspondance exacte : l'extrait reprend aussi la ponctuation qui entoure les mots (guillemets, point final).
    window, n = h[max(0, start - 8):end + 8], normalize(needle.translate(_HAN_VARIANTS))
    if n in window:
        return n
    # Ponctuation qui borde le passage (guillemet ouvrant, point final) : elle fait partie du texte vérifié.
    while end < len(h) and h[end] in '.!?",;:)。、」』！？）':
        end += 1
    while start > 0 and h[start - 1] in '"(「『（':
        start -= 1
    return h[start:end]


if __name__ == "__main__":
    # Usage : python3 -I wikisource.py <wiki> <page> [motif]
    r = parse(sys.argv[1], page=sys.argv[2])
    print(r["title"], r["revid"], len(r["text"]))
    if len(sys.argv) > 3:
        for m in re.finditer(re.escape(normalize(sys.argv[3])), normalize(r["text"]), re.I):
            t = normalize(r["text"])
            print("…" + t[max(0, m.start() - 200): m.end() + 200] + "…\n")
