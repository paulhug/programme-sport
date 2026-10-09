#!/bin/bash
# Prototype vivant de Santé 2027 : scènes produites par le vrai moteur Kotlin (`experience-2027`,
# paquet health) sur des données de démonstration synthétiques, injectées dans une page autonome.
#   tools/v2/health2027/build_health.sh [dossier-de-sortie]   # défaut : tools/v2/.out/health2027
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/tools/v2/.out/health2027}"
mkdir -p "$OUT"
ONLY=experience-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.experience.health.HealthPrototypeKt "$SRC/tools/v2/health2027/health-template.html" "$OUT" | grep -v JAVA_TOOL
