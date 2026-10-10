"""Aide à la rédaction d'un fragment du corpus (EDITORIAL-2027 §11) : chaque entrée qui porte une preuve est
vérifiée **avant** d'être écrite ; une seule preuve qui échoue arrête tout, rien n'est écrit.

    from build import Shard, ws_proof, wq_proof, web_proof
    s = Shard("sport-2.jsonl", "Sport, deuxième vague.")
    s.add(dict(id="ali-suffer", t="…", o="…", l="en", k="REAL_QUOTE", r="SOURCED", a="Muhammad Ali", …),
          proof=wq_proof("en", "Muhammad Ali"))
    s.write()   # ajoute au fragment (ou le crée), consigne les preuves au manifeste, inscrit le fragment dans shards.txt

    amend("de-uebung", {"o": "…", "r": "SOURCED", "src": "…"}, proof=web_proof(…))   # audit : même identifiant

Les preuves : `ws_proof` (Wikisource, primaire), `wq_proof` (Wikiquote, secondaire), `web_proof` (page ou fichier
du registre `sources.json`). Le champ vérifié est `t` pour un texte français, `o` (original) sinon.
"""
import datetime
import json
import re
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import themes  # noqa: E402
import verify  # noqa: E402
import wikiquote as wq  # noqa: E402
import wikisource as ws  # noqa: E402

CORPUS = verify.CORPUS
MANIFEST = verify.MANIFEST
ORDER = ["id", "t", "o", "l", "k", "r", "a", "c", "w", "u", "cat", "tone", "tag", "tr", "src", "ctx", "insp", "use", "wk", "d", "crude", "y", "geo"]


class Unverified(Exception):
    pass


def ws_proof(wiki, page, field=None):
    return {"src": "wikisource", "wiki": wiki, "page": page, "field": field}


def wq_proof(wiki, page, field=None, allow_page=False):
    """Wikiquote : la citation doit se trouver dans un élément de liste hors section douteuse
    (`allow_page` : réplique de film répartie sur plusieurs lignes d'un dialogue)."""
    return {"src": "wikiquote", "wiki": wiki, "page": page, "field": field, "allow_page": allow_page}


def web_proof(url, lang, field=None):
    return {"src": "web", "url": url, "lang": lang, "field": field}


def check(entry, proof):
    """Vérifie [entry] contre [proof] ; renvoie la ligne de manifeste, ou lève Unverified."""
    try:
        return _check(entry, proof)
    except LookupError as e:
        raise Unverified(f"{entry['id']} : source introuvable ({e})")


def _check(entry, proof):
    lang = entry.get("l", "fr")
    field = proof.get("field") or ("t" if lang == "fr" else "o")
    text = entry.get(field)
    if not text:
        raise Unverified(f"{entry['id']} : champ {field} vide")
    latin = lang == "la"
    today = datetime.date.today().isoformat()
    if proof["src"] == "wikisource":
        p = ws.parse(proof["wiki"], page=proof["page"])
        level = ws.match_level(p["text"], text, latin=latin)
        rec = {"src": "wikisource", "wiki": proof["wiki"], "page": p["title"], "revid": p["revid"],
               "url": f"https://{proof['wiki']}.wikisource.org/w/index.php?oldid={p['revid']}"}
        src_text = p["text"]
    elif proof["src"] == "wikiquote":
        level, item, p = wq.find(proof["wiki"], proof["page"], text, latin=latin)
        if level and item.get("page_only") and not proof.get("allow_page"):
            raise Unverified(f"{entry['id']} : trouvé sur la page mais pas dans une citation de liste ({proof['page']})")
        if level and item["doubtful"]:
            raise Unverified(f"{entry['id']} : seulement dans une section douteuse « {item['section']} »")
        rec = {"src": "wikiquote", "wiki": proof["wiki"], "page": p["title"], "revid": p["revid"], "secondary": True,
               "url": f"https://{proof['wiki']}.wikiquote.org/w/index.php?oldid={p['revid']}"}
        if level and item.get("section"):
            rec["section"] = item["section"][:160]
        if level and item.get("cite"):
            rec["cite"] = item["cite"][:300]
        src_text = p["text"]
    elif proof["src"] == "web":
        reg = verify.registered(proof["url"])
        if reg is None:
            raise Unverified(f"{entry['id']} : domaine hors registre sources.json ({proof['url']})")
        p = ws.fetch_url(proof["url"])
        level = ws.match_level(p["text"], text, latin=latin)
        rec = {"src": "web", "url": proof["url"]}
        if verify.is_secondary(reg):
            rec["secondary"] = True
        src_text = p["text"]
    else:
        raise ValueError(proof["src"])
    if level is None:
        raise Unverified(f"{entry['id']} : introuvable — « {text[:100]} » ({proof.get('page') or proof.get('url')})")
    rec = {"id": entry["id"], "field": field, **rec, "lang": proof.get("lang") or lang, "sha256": ws.fingerprint(src_text)}
    ex = ws.span(src_text, text, latin=latin)
    if ex:
        rec["excerpt"] = ex
        # Le niveau consigné est celui que l'extrait rejoue hors ligne (une source aux vers collés : « mots », pas « exact »).
        replay = ws.match_level(ex, text, latin=latin)
        if replay and ws._RANK[replay] < ws._RANK[level]:
            level = replay
    rec.update({"level": level, "checked": today})
    return rec


def existing_ids():
    return set(verify.corpus().keys())


def _key(text):
    return " ".join(ws.words(text or ""))


def existing_texts():
    """Textes déjà au corpus (affiché et original), normalisés en mots : pour refuser les quasi-doublons."""
    out = {}
    for _, e in verify.corpus().values():
        for f in ("t", "o"):
            k = _key(e.get(f))
            if len(k) >= 12:
                out[k] = e["id"]
    return out


def _enum(name):
    """Valeurs d'une énumération du modèle Kotlin (Category, Tone, EntryKind…), pour refuser une faute avant l'écriture."""
    src = open(os.path.join(os.path.dirname(os.path.dirname(HERE)), "editorial-2027", "src", "main", "kotlin", "com", "programmesport",
                            "editorial", "EditorialModel.kt"), encoding="utf-8").read()
    body = re.search(r"enum class " + name + r"\b[^{]*\{(.*?)\n\}", src, re.S).group(1)
    return set(re.findall(r"^\s*(?:/\*\*.*?\*/\s*)?([A-Z][A-Z_]+)\b", body, re.M)) | set(re.findall(r"[,{]\s*([A-Z][A-Z_]+)\(", body))


ENUMS = {"cat": _enum("Category"), "tone": _enum("Tone"), "k": _enum("EntryKind"), "r": _enum("Reliability"), "use": _enum("Usage")}
MEDIA = _enum("Medium")


class Shard:
    def __init__(self, name, header=None):
        self.name, self.header, self.entries, self.records, self.failures = name, header, [], [], []
        self.taken = existing_ids()
        self.texts = existing_texts()
        self.index = themes.Index()
        # Gardes de droits (EDITORIAL-2027 §12) : par œuvre protégée, 15 extraits et 400 mots au plus.
        self.excerpts = {}
        # Titres de chansons protégées : le validateur regroupe par titre, une chanson n'admet qu'un fragment.
        self.songs = {e["w"]["title"] for _, e in verify.corpus().values()
                      if e.get("use") == "SHORT_EXCERPT" and (e.get("w") or {}).get("medium") == "SONG"}
        for _, e in verify.corpus().values():
            if e.get("use") == "SHORT_EXCERPT" and e.get("w"):
                n, words = self.excerpts.get(e["w"]["title"], (0, 0))
                self.excerpts[e["w"]["title"]] = (n + 1, words + len((e.get("o") or e["t"]).split()))

    def _refuse(self, msg, strict):
        if strict:
            raise ValueError(msg)
        self.failures.append(msg)
        print("  ÉCARTÉE", msg)
        return False

    def add(self, entry, proof=None, strict=True, motif_ok=False):
        """Ajoute [entry] ; avec [proof], seulement si la preuve tient. `strict=False` : une preuve qui échoue est
        notée et l'entrée écartée, sans arrêter le lot. Une idée déjà très représentée (motif saturé, themes.py)
        est refusée sauf `motif_ok=True` : la formulation doit le mériter, la nouveauté du passeport ne suffit pas."""
        entry = dict(entry)
        entry.setdefault("l", "fr")
        if not entry.get("t") or (entry["l"] != "fr" and not entry.get("o") and entry["k"] not in ("ORIGINAL", "FICTIONAL_DIALOGUE")):
            raise ValueError(f"{entry['id']} : texte affiché (t) ou original (o) manquant")
        if entry.get("r") == "SOURCED" and not entry.get("src") and not entry.get("w"):
            raise ValueError(f"{entry['id']} : « source précise » sans référence (src ou œuvre)")
        for f, allowed in ENUMS.items():
            vals = entry.get(f) if isinstance(entry.get(f), list) else [entry.get(f)] if entry.get(f) else []
            bad = [v for v in vals if v not in allowed]
            if bad:
                raise ValueError(f"{entry['id']} : valeur inconnue pour {f} : {bad}")
        if entry.get("w") and entry["w"].get("medium") not in MEDIA:
            raise ValueError(f"{entry['id']} : média inconnu {entry['w'].get('medium')} (attendu : {sorted(MEDIA)})")
        if entry.get("wk") and len(entry["t"].split()) > 8:
            print(f"  (titre de semaine retiré : {entry['id']}, plus de 8 mots)")
            del entry["wk"]
        if entry["id"] in self.taken:
            return self._refuse(f"{entry['id']} : identifiant déjà pris", strict)
        if not re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", entry["id"]):
            raise ValueError(f"{entry['id']} : identifiant invalide (minuscules ASCII, chiffres, tirets)")
        # Quasi-doublon : le même texte (ou l'un contenu dans l'autre) est déjà au corpus.
        for f in ("t", "o"):
            k = _key(entry.get(f))
            if len(k) < 12:
                continue
            # Contenu l'un dans l'autre : doublon si les longueurs sont proches, ou si la partie commune fait au moins quatre mots
            # (« Tous pour un, un pour tous » est déjà dans « Tous pour un, un pour tous, c'est notre devise »).
            dup = next((i for t, i in self.texts.items() if (k in t or t in k) and (min(len(k), len(t)) >= 0.6 * max(len(k), len(t))
                                                                                    or min(len(k.split()), len(t.split())) >= 4)), None)
            if dup:
                return self._refuse(f"{entry['id']} : quasi-doublon de {dup}", strict)
        # Règles de EditorialCorpus.validate, vérifiées avant l'écriture plutôt qu'au test.
        if entry["k"] == "FICTION_QUOTE" and not (entry.get("c") and entry.get("w")):
            return self._refuse(f"{entry['id']} : réplique sans personnage ou sans œuvre", strict)
        if entry["k"] == "REAL_QUOTE" and not entry.get("a"):
            return self._refuse(f"{entry['id']} : citation sans auteur", strict)
        n_words = len((entry.get("o") or entry["t"]).split())
        if entry.get("use") == "SHORT_EXCERPT" and n_words > 45:
            return self._refuse(f"{entry['id']} : extrait de {n_words} mots, 45 au plus pour une œuvre protégée", strict)
        title = (entry.get("w") or {}).get("title")
        is_song = entry.get("use") == "SHORT_EXCERPT" and ((entry.get("w") or {}).get("medium") == "SONG" or title in self.songs)
        if is_song and n_words > 15:
            return self._refuse(f"{entry['id']} : fragment de chanson de {n_words} mots, 15 au plus", strict)
        if is_song and title in self.excerpts:
            return self._refuse(f"{entry['id']} : la chanson ou le titre « {title} » a déjà son fragment", strict)
        if entry.get("crude") and entry["k"] != "FICTION_QUOTE":
            return self._refuse(f"{entry['id']} : langage cru réservé aux répliques d'œuvres", strict)
        if entry.get("d", True) and len(entry["t"]) > 420:
            return self._refuse(f"{entry['id']} : {len(entry['t'])} caractères, 420 au plus pour une phrase du jour", strict)
        if entry.get("use") == "SHORT_EXCERPT" and entry.get("w"):
            n, words = self.excerpts.get(entry["w"]["title"], (0, 0))
            words += len((entry.get("o") or entry["t"]).split())
            if n + 1 > 15 or words > 400:
                return self._refuse(f"{entry['id']} : œuvre protégée « {entry['w']['title']} » déjà à {n} extraits / {words} mots", strict)
        sat = self.index.saturated(entry.get("t"), entry.get("o"))
        if sat and not motif_ok:
            return self._refuse(f"{entry['id']} : THÈME DÉJÀ TRÈS REPRÉSENTÉ — " +
                                ", ".join(f"{m} ({n} entrées)" for m, n, _ in sat), strict)
        if proof is not None:
            # Plusieurs preuves possibles : texte affiché (traduction du domaine public) et original.
            recs = []
            for pr in (proof if isinstance(proof, list) else [proof]):
                try:
                    recs.append(check(entry, pr))
                except Unverified as e:
                    if strict:
                        raise
                    self.failures.append(str(e))
                    print("  ÉCARTÉE", e)
                    return False
            if any("excerpt" not in r for r in recs):
                return self._refuse(f"{entry['id']} : preuve sans extrait rejouable (passage introuvable mot pour mot)", strict)
            self.records += recs
            print(f"  {' + '.join(r['level'] for r in recs):28s} {entry['id']}")
        self.taken.add(entry["id"])
        self.index.add(entry)
        # Règles de EditorialCorpus.validate, vérifiées avant l'écriture plutôt qu'au test.
        if entry["k"] == "FICTION_QUOTE" and not (entry.get("c") and entry.get("w")):
            return self._refuse(f"{entry['id']} : réplique sans personnage ou sans œuvre", strict)
        if entry["k"] == "REAL_QUOTE" and not entry.get("a"):
            return self._refuse(f"{entry['id']} : citation sans auteur", strict)
        n_words = len((entry.get("o") or entry["t"]).split())
        if entry.get("use") == "SHORT_EXCERPT" and n_words > 45:
            return self._refuse(f"{entry['id']} : extrait de {n_words} mots, 45 au plus pour une œuvre protégée", strict)
        title = (entry.get("w") or {}).get("title")
        is_song = entry.get("use") == "SHORT_EXCERPT" and ((entry.get("w") or {}).get("medium") == "SONG" or title in self.songs)
        if is_song and n_words > 15:
            return self._refuse(f"{entry['id']} : fragment de chanson de {n_words} mots, 15 au plus", strict)
        if is_song and title in self.excerpts:
            return self._refuse(f"{entry['id']} : la chanson ou le titre « {title} » a déjà son fragment", strict)
        if entry.get("crude") and entry["k"] != "FICTION_QUOTE":
            return self._refuse(f"{entry['id']} : langage cru réservé aux répliques d'œuvres", strict)
        if entry.get("d", True) and len(entry["t"]) > 420:
            return self._refuse(f"{entry['id']} : {len(entry['t'])} caractères, 420 au plus pour une phrase du jour", strict)
        if entry.get("use") == "SHORT_EXCERPT" and entry.get("w"):
            n, words = self.excerpts.get(entry["w"]["title"], (0, 0))
            self.excerpts[entry["w"]["title"]] = (n + 1, words + len((entry.get("o") or entry["t"]).split()))
            if entry["w"].get("medium") == "SONG":
                self.songs.add(entry["w"]["title"])
        for f in ("t", "o"):
            k = _key(entry.get(f))
            if len(k) >= 12:
                self.texts[k] = entry["id"]
        unknown = set(entry) - set(ORDER)
        assert not unknown, f"{entry['id']} : clés inconnues {unknown}"
        self.entries.append({k: entry[k] for k in ORDER if k in entry and entry[k] not in (None, [], "")})
        return True

    def write(self):
        path = os.path.join(CORPUS, self.name)
        new_file = not os.path.exists(path)
        with open(path, "a", encoding="utf-8") as f:
            if new_file and self.header:
                f.write("// " + self.header + "\n")
            for e in self.entries:
                f.write(json.dumps(e, ensure_ascii=False, separators=(",", ":")) + "\n")
        old = verify.manifest()
        keys = {(r["id"], r["field"]) for r in self.records}
        with open(MANIFEST, "w", encoding="utf-8") as f:
            for r in [r for r in old if (r["id"], r["field"]) not in keys] + self.records:
                f.write(json.dumps(r, ensure_ascii=False, separators=(",", ":")) + "\n")
        shards = [l.strip() for l in open(os.path.join(CORPUS, "shards.txt"), encoding="utf-8")]
        if self.name not in shards:
            with open(os.path.join(CORPUS, "shards.txt"), "a", encoding="utf-8") as f:
                f.write(self.name + "\n")
        print(f"{len(self.entries)} entrées → {self.name} ({len(self.records)} preuves, {len(self.failures)} écartées)")
        # Le fragment peut servir à plusieurs lots : ce qui est écrit ne l'est qu'une fois.
        self.entries, self.records, self.failures = [], [], []
        return self


def withdraw(entry_id):
    """Retire une entrée **jamais publiée** (ajoutée depuis le dernier commit) et ses preuves. Une entrée publiée garde
    son identifiant : on la corrige ou la rétrograde avec `amend`, on ne la retire pas."""
    shard, _ = verify.corpus()[entry_id]
    path = os.path.join(CORPUS, shard)
    lines = [l for l in open(path, encoding="utf-8").read().split("\n") if not (l.startswith("{") and json.loads(l)["id"] == entry_id)]
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    kept = [r for r in verify.manifest() if r["id"] != entry_id]
    with open(MANIFEST, "w", encoding="utf-8") as f:
        for r in kept:
            f.write(json.dumps(r, ensure_ascii=False, separators=(",", ":")) + "\n")
    print(f"  retirée {entry_id}")


def amend(entry_id, changes, proof=None, drop_proofs=False):
    """Audit d'une entrée existante (EDITORIAL-2027 §12) : applique [changes] (valeur `None` = retirer la clé) en
    gardant l'identifiant et la place dans le fragment. Avec [proof], l'entrée modifiée doit tenir sa preuve, qui
    remplace au manifeste celles du même champ ; `drop_proofs` retire les preuves devenues fausses (rétrogradation)."""
    entries = verify.corpus()
    if entry_id not in entries:
        raise ValueError(f"{entry_id} : absent du corpus")
    shard, old = entries[entry_id]
    entry = dict(old)
    for k, v in changes.items():
        if v is None:
            entry.pop(k, None)
        else:
            entry[k] = v
    unknown = set(entry) - set(ORDER)
    assert not unknown, f"{entry_id} : clés inconnues {unknown}"
    if entry.get("r") == "SOURCED" and not entry.get("src") and not entry.get("w"):
        raise ValueError(f"{entry_id} : « source précise » sans référence (src ou œuvre)")
    recs = [check(entry, pr) for pr in (proof if isinstance(proof, list) else [proof] if proof else [])]
    entry = {k: entry[k] for k in ORDER if k in entry and entry[k] not in (None, [], "")}
    fields = {r["field"] for r in recs}
    kept = []
    for r in verify.manifest():
        if r["id"] != entry_id:
            kept.append(r)
        elif drop_proofs or r["field"] in fields:
            continue
        elif r["field"] in changes:
            raise ValueError(f"{entry_id} : champ {r['field']} modifié sans nouvelle preuve")
        else:
            kept.append(r)
    path = os.path.join(CORPUS, shard)
    lines = open(path, encoding="utf-8").read().split("\n")
    for i, line in enumerate(lines):
        if line.startswith("{") and json.loads(line)["id"] == entry_id:
            lines[i] = json.dumps(entry, ensure_ascii=False, separators=(",", ":"))
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    with open(MANIFEST, "w", encoding="utf-8") as f:
        for r in kept + recs:
            f.write(json.dumps(r, ensure_ascii=False, separators=(",", ":")) + "\n")
    print(f"  amendée {' + '.join(r['level'] for r in recs) or '(sans preuve)':22s} {entry_id}")
    return entry
