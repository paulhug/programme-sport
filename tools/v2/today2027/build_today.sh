#!/bin/bash
# Prototype vivant d'Aujourd'hui 2027 : scènes produites par le vrai composeur Kotlin
# (`experience-2027`) sur des données de démonstration, carte musculaire rendue par l'atlas 2027.
#   tools/v2/today2027/build_today.sh [dossier-de-sortie]   # défaut : tools/v2/.out/today2027
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/tools/v2/.out/today2027}"
mkdir -p "$OUT"
ONLY=experience-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.experience.today.TodayPrototypeKt "$SRC/tools/v2/today2027/today-template.html" "$OUT" | grep -v JAVA_TOOL
