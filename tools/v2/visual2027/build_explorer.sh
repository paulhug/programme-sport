#!/bin/bash
# Prototype vivant de l'explorateur d'exercice (page + un fichier de données par thème), produit par
# les moteurs Kotlin eux-mêmes ; aucun réseau, aucune donnée personnelle.
#   tools/v2/visual2027/build_explorer.sh [dossier-de-sortie]   # défaut : tools/v2/.out/explorer
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/tools/v2/.out/explorer}"
mkdir -p "$OUT"
ONLY=exercise-visual-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.visual.explorer.ExplorerPrototype "$OUT/explorer.html" "$SRC/tools/v2/visual2027/explorer-template.html" | grep -v JAVA_TOOL
