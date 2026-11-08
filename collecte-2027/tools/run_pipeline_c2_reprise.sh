#!/bin/sh
# Campagne 2 (reprise) : l'index global est reconstruit sur le corpus déjà publié
# (index officiel + campagne 1), puis la campagne 2 est rejouée contre lui.
set -e
cd "$(dirname "$0")/.."

echo "== 0. index global reconstruit sur ce qui est déjà publié"
python3 - <<'PY'
import json
from pathlib import Path
spec = [{"kind": "app", "path": "data/official-index.jsonl", "corpus": "official-index",
         "branch": "main", "sha": "48d1b28a6c2dee5b72ff9e619f9199cbcd33b930"}]
for p in sorted(Path("data/lots").glob("lot-0[01][0-5].app.jsonl")):
    spec.append({"kind": "app", "path": str(p), "corpus": "lots-minimax",
                 "branch": "minimax/editorial-citations-5000-20261108"})
Path("data/dedup-spec.json").write_text(json.dumps(spec, ensure_ascii=False, indent=1), encoding="utf-8")
print("corpus de l'index :", len(spec), "sources")
PY
python3 tools/dedup.py build --spec data/dedup-spec.json --index data/dedup-index.json

echo "== 1. dédoublonnage de la campagne 2"
python3 tools/dedup.py check --index data/dedup-index.json \
    --candidates data/candidates-c2.filtered.jsonl --out data/dedup-report-c2.jsonl --admit-new

echo "== 2. lots 016+"
python3 tools/make_lots.py --candidates data/candidates-c2.filtered.jsonl \
    --report data/dedup-report-c2.jsonl --per-author 120 --per-work 45 --lot-size 500 \
    --first-lot 16 --already data/lots/lot-0[01][0-5].app.jsonl \
    --manifest data/lots/manifest-c2.json

echo "== 3. preuve documentaire"
python3 tools/verify_sources.py --candidates data/lots/lot-0[1-9][0-9].candidates.jsonl \
    --report reports/source-proof-c2.txt

echo "== 4. retrait des citations non retrouvées"
python3 tools/filter_verified.py --lots-dir data/lots --manifest data/lots/manifest-c2.json

echo "== 5. validation"
python3 tools/validate_entries.py --entries data/lots/lot-0[1-9][0-9].app.jsonl \
    --report reports/validation-c2.txt

echo "== 6. fusion des manifestes de lots"
python3 - <<'PY'
import json
from pathlib import Path
m1 = json.loads(Path("data/lots/manifest.json").read_text(encoding="utf-8"))
m1["lots"] = [l for l in m1["lots"] if int(l["lot"].split("-")[1]) <= 15]
m2 = json.loads(Path("data/lots/manifest-c2.json").read_text(encoding="utf-8"))
m1["lots"] += m2["lots"]
for l in m1["lots"]:
    p = Path(l["app_file"])
    if p.exists():
        l["count"] = len([x for x in p.read_text(encoding="utf-8").splitlines() if x.strip()])
m1["total"] = sum(l["count"] for l in m1["lots"])
m1["caps"] = {"campagne_1": {"per_author": 45, "per_work": 18, "lot_size": 500},
              "campagne_2": {"per_author": 120, "per_work": 45, "lot_size": 500}}
Path("data/lots/manifest.json").write_text(json.dumps(m1, ensure_ascii=False, indent=1), encoding="utf-8")
print("TOTAL :", m1["total"], "citations dans", len(m1["lots"]), "lots")
PY

echo "== terminé"
