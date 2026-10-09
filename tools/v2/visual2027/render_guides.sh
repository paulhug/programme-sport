#!/bin/bash
# Planches pédagogiques des guides 2027 (version statique complète = mouvement réduit), produites par
# les moteurs Kotlin puis rendues par le Chromium local :
#   tools/v2/visual2027/render_guides.sh [dossier-de-sortie] [thèmes]   # défaut : docs/contracts/previews, "light"
set -e
SRC="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="${1:-$SRC/docs/contracts/previews}"
THEMES="${2:-light}"
TMP="$SRC/tools/v2/.out/guides2027"
mkdir -p "$TMP" "$OUT"
export NODE_GLOBAL="${NODE_GLOBAL:-/opt/node22/lib/node_modules}"
ONLY=exercise-visual-2027 "$SRC/tools/v2/harness.sh" test >/dev/null
"$SRC/tools/v2/harness.sh" run com.programmesport.visual.guide.GuideSheets "$TMP" | grep -v JAVA_TOOL
for f in "$TMP"/*-guide-*.svg; do
  t=$(basename "$f" .svg | sed 's/.*-//'); case " $THEMES " in *" $t "*) ;; *) continue ;; esac
  H=$(grep -o 'height="[0-9]*"' "$f" | head -1 | grep -o '[0-9]*')
  node "$SRC/tools/v2/render_svg.js" "$f" "${f%.svg}.png" 1600 "$H"
done
python3 -I - "$TMP" "$OUT" "$THEMES" <<'PY'
import sys, glob, os
from PIL import Image
tmp, out, themes = sys.argv[1], sys.argv[2], sys.argv[3].split()
for f in sorted(glob.glob(f"{tmp}/*-guide-*.png")):
    name = os.path.basename(f)[:-4]            # bench-guide-a-light
    ex, _, page, theme = name.rsplit("-", 3)
    if theme not in themes: continue
    im = Image.open(f).convert("RGB"); im = im.resize((im.width * 3 // 4, im.height * 3 // 4), Image.LANCZOS)
    im.quantize(colors=256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(f"{out}/exercise-guide-{ex}-{page}-{theme}.png", optimize=True)
PY
