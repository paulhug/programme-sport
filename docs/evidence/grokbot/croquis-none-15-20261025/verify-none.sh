#!/usr/bin/env bash
# Vérifie que les 15 ids n'ont ni posture rédigée ni admission AUTHORED.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
IDS=(arm_circle cable_crunch cat_cow db_fly hip90 hip_abduction hip_adduction pallof pec_deck reverse_fly reverse_pec_deck side_plank thoracic turkish_getup woodchop)
fail=0
for id in "${IDS[@]}"; do
  if [[ -f "$ROOT/exercise-visual-2027/src/main/resources/poses2027/${id}.json" ]]; then
    echo "FAIL: pose exists for $id"; fail=1
  else
    echo "OK: pas de pose pour $id"
  fi
done
python3 - "$ROOT" <<'PY'
import json, sys
from pathlib import Path
root = Path(sys.argv[1])
ids = ["arm_circle","cable_crunch","cat_cow","db_fly","hip90","hip_abduction","hip_adduction","pallof","pec_deck","reverse_fly","reverse_pec_deck","side_plank","thoracic","turkish_getup","woodchop"]
decl = json.loads((root/"exercise-visual-2027/src/main/resources/illustration-declarations-2027.json").read_text())
fail = 0
for i in ids:
    d = decl["entries"].get(i, "")
    if not str(d).startswith("NONE"):
        print(f"FAIL: déclaration de {i} n'est pas NONE: {d[:80]}")
        fail = 1
    else:
        print(f"OK: déclaration NONE pour {i}")
p = root/"exercise-visual-2027/src/main/resources"
for name in ["illustration-admissions-lcl25.json","illustration-admissions-lcl30.json","illustration-admissions-lcl31.json","illustration-admissions-lcl32.json","illustration-admissions-lcl33.json"]:
    e = json.loads((p/name).read_text())["entries"]
    hit = [i for i in ids if i in e]
    if hit:
        print(f"FAIL: {name} admet {hit}"); fail = 1
sys.exit(fail)
PY
exit $fail
