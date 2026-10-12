#!/bin/bash
# Prototype vivant de Santé 2027 : scènes produites par le vrai moteur Kotlin (`experience-2027`,
# paquet health) sur des données de démonstration synthétiques, injectées dans une page autonome.
#   tools/v2/health2027/build_health.sh [dossier-de-sortie] [captures-compose]   # défaut : tools/v2/.out/health2027
# captures-compose : dossier produit par `tools/v2/compose-check/compose-check.sh render` (galerie facultative).
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/tools/v2/.out/health2027}"
mkdir -p "$OUT"
ONLY=experience-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.experience.health.HealthPrototypeKt "$SRC/tools/v2/health2027/health-template.html" "$OUT" ${2:+"$2"} | grep -v JAVA_TOOL
