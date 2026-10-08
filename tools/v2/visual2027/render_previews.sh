#!/bin/bash
# Aperçus officiels de la phase 3 (atlas anatomique 2027 et visuels d'exercice 2027), produits par
# les moteurs Kotlin eux-mêmes puis rendus par le Chromium local (aucun réseau) :
#   tools/v2/visual2027/render_previews.sh [dossier-de-sortie]   # défaut : docs/contracts/previews
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/docs/contracts/previews}"
TMP="$SRC/tools/v2/.out/previews2027"
mkdir -p "$TMP/atlas" "$TMP/visual" "$OUT"
export NODE_GLOBAL="${NODE_GLOBAL:-/opt/node22/lib/node_modules}"
ONLY=exercise-visual-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.anatomy.Atlas2027Previews "$TMP/atlas" | grep -v JAVA_TOOL
"$SRC/tools/v2/harness.sh" run com.programmesport.visual.VisualPreviews "$TMP/visual" | grep -v JAVA_TOOL
r() { node "$SRC/tools/v2/render_svg.js" "$1" "${1%.svg}.png" "$2" "$3"; }
for t in light dark; do
  r "$TMP/atlas/body-$t.svg" 820 1000; r "$TMP/atlas/exercise-$t.svg" 820 1000; r "$TMP/atlas/modes-$t.svg" 1240 1000
  for e in bench pullup back_squat pushup deadlift; do r "$TMP/visual/$e-sheet-$t.svg" 1600 1090; done
done
python3 -I - "$TMP" "$OUT" <<'PY'
import sys
from PIL import Image
tmp, out = sys.argv[1], sys.argv[2]
def save(im, name):
    im.convert("RGB").quantize(colors=256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(f"{out}/{name}", optimize=True)
for t in ("light", "dark"):
    a = Image.open(f"{tmp}/atlas/body-{t}.png"); b = Image.open(f"{tmp}/atlas/exercise-{t}.png")
    c = Image.new("RGB", (1640, 1000)); c.paste(a, (0, 0)); c.paste(b, (820, 0)); save(c.resize((1230, 750), Image.LANCZOS), f"anatomy-2027-{t}.png")
    save(Image.open(f"{tmp}/atlas/modes-{t}.png").resize((930, 750), Image.LANCZOS), f"anatomy-2027-modes-{t}.png")
    ims = [Image.open(f"{tmp}/visual/{e}-sheet-{t}.png").resize((800, 545), Image.LANCZOS) for e in ("bench", "pullup", "back_squat", "pushup", "deadlift")]
    g = Image.new("RGB", (1600, 1635), (0, 0, 0))
    for i, im in enumerate(ims): g.paste(im, ((i % 2) * 800, (i // 2) * 545))
    save(g, f"exercise-2027-sheets-{t}.png")
save(Image.open(f"{tmp}/visual/back_squat-sheet-dark.png"), "exercise-2027-squat-dark.png")
save(Image.open(f"{tmp}/visual/bench-sheet-light.png"), "exercise-2027-bench-light.png")
PY
ls -la "$OUT" | grep 2027
