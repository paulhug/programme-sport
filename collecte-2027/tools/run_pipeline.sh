#!/bin/sh
# Chaîne complète : candidats -> filtre qualité -> dédoublonnage -> lots -> contrôles.
# Chaque étape est rejouable seule ; ce script ne fait que les enchaîner.
set -e
cd "$(dirname "$0")/.."

echo "== 1. construction des entrées"
python3 tools/build_entries.py --candidates data/candidates-raw.jsonl --lot lot001 \
    --out /tmp/prose.cand.jsonl --app-out /tmp/prose.app.jsonl --kind REAL_QUOTE
python3 tools/build_entries.py --candidates data/candidates-plays.jsonl --lot lot002 \
    --out /tmp/plays.cand.jsonl --app-out /tmp/plays.app.jsonl --kind FICTION_QUOTE
cat /tmp/prose.cand.jsonl /tmp/plays.cand.jsonl > data/candidates.jsonl

echo "== 2. filtre de qualité (citations autoportantes)"
python3 tools/filter_quality.py --candidates data/candidates.jsonl \
    --out data/candidates.filtered.jsonl --report reports/quality-filter.json

echo "== 3. index anti-doublons global"
python3 tools/dedup.py build --spec data/dedup-spec.json --index data/dedup-index.json
python3 tools/dedup.py check --index data/dedup-index.json \
    --candidates data/candidates.filtered.jsonl --out data/dedup-report.jsonl --admit-new

echo "== 4. lots"
rm -f data/lots/*.jsonl
python3 tools/make_lots.py --candidates data/candidates.filtered.jsonl \
    --report data/dedup-report.jsonl --per-author 120 --per-work 45 --lot-size 500

echo "== 5. preuve documentaire"
python3 tools/verify_sources.py --candidates data/lots/lot-*.candidates.jsonl \
    --report reports/source-proof.txt

echo "== 6. retrait des citations non retrouvées"
python3 tools/filter_verified.py

echo "== 7. validation (règles de l'application)"
python3 tools/validate_entries.py --entries data/lots/lot-*.app.jsonl --report reports/validation.txt

echo "== 8. préparation de la publication"
python3 tools/prepare_publication.py

echo "== terminé"
