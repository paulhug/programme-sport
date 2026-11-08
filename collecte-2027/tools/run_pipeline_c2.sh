#!/bin/sh
# Campagne 2 : nouveaux corpus (classiques étrangers traduits, genres Hapitants) ->
# memes lots, memes controles. Ne touche pas aux lots deja publies (001..015).
set -e
cd "$(dirname "$0")/.."

echo "== A. sources de la campagne 2"
python3 - <<'PY'
import json
from pathlib import Path
man = json.loads(Path("sources/manifest.json").read_text(encoding="utf-8"))
old = json.loads(Path("data/manifest-published.json").read_text(encoding="utf-8"))
old_ids = {s["slug"] for s in old["sources"]}
new = [s for s in man["sources"] if s["slug"] not in old_ids]
Path("sources/manifest-campagne2.json").write_text(
    json.dumps({"generated_at": man.get("generated_at"), "count": len(new), "sources": new},
               ensure_ascii=False, indent=1), encoding="utf-8")
print("sources de la campagne 2 :", len(new))
PY

echo "== B. extraction"
python3 tools/extract.py --manifest sources/manifest-campagne2.json \
    --out data/candidates-raw-c2.jsonl --max-per-book 40 --min-score 3.0
python3 tools/extract_plays.py --manifest sources/manifest-campagne2.json \
    --out data/candidates-plays-c2.jsonl

echo "== C. construction des entrees"
python3 tools/build_entries.py --candidates data/candidates-raw-c2.jsonl --lot lot001 \
    --out /tmp/c2-prose.cand.jsonl --app-out /tmp/c2-prose.app.jsonl --kind REAL_QUOTE
python3 tools/build_entries.py --candidates data/candidates-plays-c2.jsonl --lot lot002 \
    --out /tmp/c2-plays.cand.jsonl --app-out /tmp/c2-plays.app.jsonl --kind FICTION_QUOTE
cat /tmp/c2-prose.cand.jsonl /tmp/c2-plays.cand.jsonl > data/candidates-c2.jsonl

echo "== D. filtre de qualite"
python3 tools/filter_quality.py --candidates data/candidates-c2.jsonl \
    --out data/candidates-c2.filtered.jsonl --report reports/quality-filter-c2.json

echo "== E. dedoublonnage global (contre l'index deja publie)"
python3 tools/dedup.py check --index data/dedup-index.json \
    --candidates data/candidates-c2.filtered.jsonl --out data/dedup-report-c2.jsonl --admit-new

echo "== F. lots 016+"
python3 tools/make_lots.py --candidates data/candidates-c2.filtered.jsonl \
    --report data/dedup-report-c2.jsonl --per-author 120 --per-work 45 --lot-size 500 \
    --first-lot 16 --already data/lots/lot-0[01][0-5].app.jsonl \
    --manifest data/lots/manifest-c2.json

echo "== G. preuve documentaire"
python3 tools/verify_sources.py --candidates data/lots/lot-0[1-9][0-9].candidates.jsonl \
    --report reports/source-proof-c2.txt

echo "== G2. retrait des citations non retrouvees"
python3 tools/filter_verified.py --lots-dir data/lots --manifest data/lots/manifest-c2.json

echo "== H. validation"
python3 tools/validate_entries.py --entries data/lots/lot-0[1-9][0-9].app.jsonl \
    --report reports/validation-c2.txt

echo "== termine"
