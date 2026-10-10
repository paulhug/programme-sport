"""Rejoue la vérification des citations sourcées (contrat EDITORIAL-2027, « Sources vérifiées »).

Chaque ligne de `verified.jsonl` relie une entrée du corpus à une révision précise d'une page
Wikisource et au niveau de correspondance obtenu : « exact », « mots », ou « mots, orthographe
modernisée ». La vérification relit la révision épinglée (cache local) et exige au moins le même niveau.

    python3 -I tools/editorial/verify.py            # tout le manifeste
    python3 -I tools/editorial/verify.py --offline  # cohérence manifeste ↔ corpus seulement, sans réseau
"""
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import wikisource as ws  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
CORPUS = os.path.join(ROOT, "editorial-2027", "src", "main", "resources", "editorial")
MANIFEST = os.path.join(HERE, "verified.jsonl")
RANK = {"mots, orthographe modernisée": 1, "mots": 2, "exact": 3}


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


def main(argv):
    offline = "--offline" in argv
    entries, records, problems = corpus(), manifest(), []
    seen = set()
    for r in records:
        key = (r["id"], r["field"])
        if key in seen:
            problems.append(f"{r['id']} : vérifié deux fois ({r['field']})")
        seen.add(key)
        if r["id"] not in entries:
            problems.append(f"{r['id']} : absent du corpus")
            continue
        shard, e = entries[r["id"]]
        text = e.get(r["field"])
        if not text:
            problems.append(f"{r['id']} : champ {r['field']} vide")
            continue
        if offline:
            continue
        page = ws.parse(r["wiki"], oldid=r["revid"])
        level = ws.match_level(page["text"], text)
        if level is None or RANK[level] < RANK[r["level"]]:
            problems.append(f"{r['id']} : {level or 'introuvable'} dans {r['wiki']}:{r['page']}@{r['revid']} (attendu : {r['level']})")
    print(f"{len(records)} citations au manifeste, {len(problems)} problème(s){' (hors ligne)' if offline else ''}")
    for p in problems:
        print("  -", p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
