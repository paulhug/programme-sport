#!/bin/bash
# Livraison d'un lot admis, en une commande : décisions → installation → registre → verrou → garde-fou → tests du module.
# Ne commite rien : affiche le bilan ; le commit, la fiche et le relais restent une décision de Claude.
set -e
S=/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad
cd /home/user/programme-sport
H="ONLY=exercise-visual-2027 PATH=$S/bin:$PATH"
before=$(ls exercise-visual-2027/src/main/resources/poses2027 | wc -l)
python3 $S/l24/admit.py $S/l24/decisions.json $S/l24/evid > $S/l24/admit.out 2>&1 || true
head -1 $S/l24/admit.out
python3 $S/l24/install.py $S/l24/decisions.json L-CL-24 | cut -c1-120
python3 tools/v2/illustration_register.py $S/merge/revues.json $S/l24/redaction.json content/src/main/resources/base-fr.json \
  exercise-visual-2027/src/main/resources/illustration-review-2027.json docs/design/INVENTAIRE-ILLUSTRATIONS-047.md \
  $(date -u +%F) https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E --guides docs/evidence/claude-l-cl-24/guides.json --lot L-CL-24 | tail -1
grep "Montré désormais" docs/design/INVENTAIRE-ILLUSTRATIONS-047.md
env $H tools/v2/harness.sh build 2>&1 | grep -E "BUILD|e: "
env $H tools/v2/harness.sh run com.programmesport.visual.AuthoredRenderLock2027 2>&1 | grep postures
bash $S/tools/guard.sh 2>&1 | tail -1
env $H tools/v2/harness.sh test 2>&1 | grep -E "^OK|FAIL|Tests run"
mkdir -p docs/evidence/claude-l-cl-24/reviews && cp $S/l24/evid/*.json docs/evidence/claude-l-cl-24/reviews/
after=$(ls exercise-visual-2027/src/main/resources/poses2027 | wc -l)
echo "postures : $before → $after"
