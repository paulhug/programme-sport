#!/bin/bash
# Atelier d'illustration (L-CL-24) — aperçus des postures rédigées d'un dossier, sans Android.
#   tools/v2/atelier/apercu.sh [--build] <dossier des specs> <sortie> [id…]
# --build : recompile d'abord le module (une seule fois avant un lot ; jamais pendant que d'autres aperçus tournent).
# Écrit, par exercice, step-<i>.svg/.png (chaque étape de la fiche, départ en fantôme), thumb, report.json (écarts des
# contrôles) et, si la spec a des angles libres, solved.json (la spec à livrer, en angles explicites). Affiche les écarts.
# Un rapport vide ne valide rien : la revue visuelle de chaque étape décide.
set -e
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
cd "$ROOT"
if [ "$1" = "--build" ]; then shift; ONLY=exercise-visual-2027 tools/v2/harness.sh build > "${TMPDIR:-/tmp}/atelier-build.log" 2>&1 || { tail -20 "${TMPDIR:-/tmp}/atelier-build.log"; exit 1; }; fi
SPECS=$1; OUT=$2; shift 2
rm -rf "$OUT"
ONLY=exercise-visual-2027 tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews "$SPECS" "$OUT" "$@" 2>&1 | grep -v JAVA_TOOL
node tools/v2/render_svgs.js "$OUT" > /dev/null 2>&1
