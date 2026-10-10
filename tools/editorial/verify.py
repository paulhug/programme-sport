"""Rejoue la vérification des citations sourcées (contrat EDITORIAL-2027 §11).

Chaque ligne de `verified.jsonl` relie un champ d'une entrée du corpus (`t`, texte affiché, ou `o`,
original) à une source précise et au niveau de correspondance obtenu (voir `wikisource._RANK`) :

- `src` : `wikisource` (primaire), `wikiquote` (transcription secondaire, `secondary: true`) ou `web`
  (page ou fichier hors Wikimedia, domaine inscrit au registre `sources.json` ; `secondary: true` quand le registre
  la dit secondaire) ;
- `wiki`, `page`, `revid` pour Wikimedia ; `url` pour toutes ;
- `sha256` : empreinte du texte extrait de la source au moment de la vérification ;
- `excerpt` : le passage de la source qui a vérifié le texte (normalisé typographiquement) ;
- `lang`, `level`, `checked` (date).

    python3 -I tools/editorial/verify.py            # relit chaque source (cache local, sinon réseau)
    python3 -I tools/editorial/verify.py --offline  # sans réseau : manifeste ↔ corpus, et chaque texte
                                                    # retrouvé dans l'extrait consigné au même niveau
"""
import json
import os
import sys
import urllib.parse

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import wikisource as ws  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
CORPUS = os.path.join(ROOT, "editorial-2027", "src", "main", "resources", "editorial")
MANIFEST = os.path.join(HERE, "verified.jsonl")
RANK = ws._RANK
SOURCES = ("wikisource", "wikiquote", "web")


def corpus():
    shards = [l.strip() for l in open(os.path.join(CORPUS, "shards.txt"), encoding="utf-8") if l.strip() and not l.startswith("#")]
    out = {}
    for s in shards:
        for line in open(os.path.join(CORPUS, s), encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("//"):
                e = json.loads(line)
                out[e["id"]] = (s, e)
    return out


def manifest():
    if not os.path.exists(MANIFEST):
        return []
    return [json.loads(l) for l in open(MANIFEST, encoding="utf-8") if l.strip()]


def source_text(r):
    """Texte de la source épinglée : révision Wikimedia, ou page web (cache)."""
    if r.get("src", "wikisource") in ("wikisource", "wikiquote"):
        return ws.parse(r["wiki"], oldid=r["revid"], project=r.get("src", "wikisource"))["text"]
    return ws.fetch_url(r["url"])["text"]


def registry():
    with open(os.path.join(HERE, "sources.json"), encoding="utf-8") as f:
        return json.load(f)["sources"]


def registered(url):
    """Entrée du registre `sources.json` dont relève [url] (domaine exact), ou None : une page hors registre n'est jamais
    une preuve."""
    netloc = urllib.parse.urlparse(url).netloc.lower()
    return next((s for s in registry() if netloc in s["domains"]), None)


def is_secondary(source):
    return source["kind"].startswith("secondaire")


def is_latin(r):
    return r.get("lang") == "la" or r.get("wiki") == "la"


def main(argv):
    offline = "--offline" in argv
    entries, records, problems, notes = corpus(), manifest(), [], []
    seen = set()
    for r in records:
        key = (r["id"], r["field"])
        if key in seen:
            problems.append(f"{r['id']} : vérifié deux fois ({r['field']})")
        seen.add(key)
        if r.get("src", "wikisource") not in SOURCES:
            problems.append(f"{r['id']} : source inconnue {r.get('src')}")
        if r.get("src") == "web":
            reg = registered(r["url"])
            if reg is None:
                problems.append(f"{r['id']} : domaine hors registre sources.json ({r['url']})")
            elif is_secondary(reg) != bool(r.get("secondary")):
                problems.append(f"{r['id']} : source {reg['id']} {'secondaire' if is_secondary(reg) else 'primaire'}, "
                                f"marque secondary={bool(r.get('secondary'))} au manifeste")
        if r["level"] not in RANK:
            problems.append(f"{r['id']} : niveau inconnu {r['level']}")
            continue
        if r["id"] not in entries:
            problems.append(f"{r['id']} : absent du corpus")
            continue
        shard, e = entries[r["id"]]
        text = e.get(r["field"])
        if not text:
            problems.append(f"{r['id']} : champ {r['field']} vide")
            continue
        if offline:
            # L'extrait consigné doit à lui seul contenir le texte au niveau annoncé (rejeu sans mémoire de session).
            ex = r.get("excerpt")
            if ex is None:
                if r["level"] != "lettres, espaces de la source manquants":
                    problems.append(f"{r['id']} : extrait de source manquant")
                continue
            lv = ws.match_level(ex, text, latin=is_latin(r))
            if lv is None or RANK[lv] < RANK[r["level"]]:
                problems.append(f"{r['id']} : l'extrait consigné ne vérifie pas le texte ({lv or 'introuvable'}, attendu {r['level']})")
            continue
        src = source_text(r)
        level = ws.match_level(src, text, latin=is_latin(r))
        where = r.get("url") or f"{r['wiki']}:{r['page']}@{r['revid']}"
        if level is None or RANK[level] < RANK[r["level"]]:
            problems.append(f"{r['id']} : {level or 'introuvable'} dans {where} (attendu : {r['level']})")
        elif r.get("sha256") and ws.fingerprint(src) != r["sha256"]:
            # Rendu d'une ancienne révision avec des modèles actuels, ou page web modifiée : le texte est toujours retrouvé.
            notes.append(f"{r['id']} : empreinte changée ({where}), texte toujours vérifié")
    print(f"{len(records)} citations au manifeste, {len(problems)} problème(s){' (hors ligne)' if offline else ''}")
    for p in problems:
        print("  -", p)
    for n in notes:
        print("  note :", n)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
