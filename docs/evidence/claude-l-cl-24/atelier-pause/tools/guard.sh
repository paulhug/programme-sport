#!/bin/bash
# Garde-fou : chaque image relue (36 admises L-CL-22, lot 1, retouches) se rend identique au pixel avec l'outil actuel.
S=/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad
cd /home/user/programme-sport
OUTDIR=${V2_HARNESS_OUT:+V2_HARNESS_OUT=$V2_HARNESS_OUT}
tot=0; bad=0
check() { # <dossier specs> <dossier relu>
  local tmp=$S/l24/guard-tmp/$(basename $(dirname $2))-$(basename $2); rm -rf $tmp
  ONLY=exercise-visual-2027 PATH=$S/bin:$PATH tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews $1 $tmp >/dev/null 2>&1
  for svg in $2/*/*.svg; do rel=${svg#$2/}; id=${rel%%/*}; [ -f $1/$id.json ] || continue; tot=$((tot+1)); cmp -s $svg $tmp/$rel || { bad=$((bad+1)); echo "DIFF $2 $rel"; }; done
}
check exercise-visual-2027/src/main/resources/poses2027 $S/l24/auth-before
for fam in $S/l24/batch1/*/; do check $fam/final $fam/final-out; done
for fam in $S/l24/batch2/*/ $S/l24/batch3/*/; do [ -d $fam/final-out ] && check $fam/final $fam/final-out; done
for r in $S/l24/retouche*/; do check $r/final $r/final-out; done
echo "garde-fou : $tot svg, $bad écart(s)"
