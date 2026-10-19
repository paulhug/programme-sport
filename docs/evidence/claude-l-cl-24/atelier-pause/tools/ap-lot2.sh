#!/bin/bash
# Aperçus du lot 2, outil figé (frozen-out) : les constructions de l'atelier ne gênent pas les illustrateurs : ap-run.sh <dossier specs> <sortie> [id…]
cd /home/user/programme-sport
SPECS=$1; OUT=$2; shift 2
rm -rf $OUT; V2_HARNESS_OUT=/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/frozen-out ONLY=exercise-visual-2027 PATH=/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/bin:$PATH tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews $SPECS $OUT "$@" 2>&1 | grep -v JAVA_TOOL
node tools/v2/render_svgs.js $OUT > /dev/null 2>&1
python3 tools/v2/atelier/planche.py $OUT $OUT/planche.png > /dev/null 2>&1
