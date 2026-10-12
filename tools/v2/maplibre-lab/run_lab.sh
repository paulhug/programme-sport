#!/bin/bash
# Laboratoire MapLibre V2, de bout en bout, hors appareil :
#  1. styles V2 (clair, sombre, hors ligne) remplis avec le trek public réel + mesures JVM ;
#  2. extraction EN LECTURE SEULE du style réel de Work à une référence Git, compilation, export ;
#  3. validation de tous les styles par le validateur officiel MapLibre + contrôles du projet ;
#  4. rendu d'essai MapLibre GL JS (Chromium logiciel, réseau coupé, tuiles distantes retirées).
# Rien n'est écrit dans le dépôt : tout va dans $OUT (défaut : tools/v2/.out/maplibre-lab).
#   tools/v2/maplibre-lab/run_lab.sh [référence Work]
set -e
H="$(cd "$(dirname "$0")" && pwd)"; SRC="$(cd "$H/../../.." && pwd)"
REF="${1:-origin/chatgpt/samsung-health-android-043}"
OUT="${OUT:-$SRC/tools/v2/.out/maplibre-lab}"; mkdir -p "$OUT"
L=$SRC/tools/local-jvm-harness/libs; O=$SRC/tools/v2/.out
[ -d "$H/node_modules/maplibre-gl" ] || (cd "$H" && npm ci --no-audit --no-fund --ignore-scripts)
"$SRC/tools/v2/harness.sh" build > "$OUT/build.log"
"$SRC/tools/v2/harness.sh" run com.programmesport.map.MapBench "$OUT/v2" | grep -v JAVA_TOOL | tee "$OUT/bench.txt"
python3 "$H/extract_work_style.py" --ref "$REF" --out "$OUT/work"
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
CP="$DEPS$O/domain-model:$O/engine-core:$O/map-v2:$O/map-v2-test"
java -Xmx2g -cp "$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$L/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar -no-stdlib -jvm-target 17 -nowarn \
  -cp "$CP" -d "$OUT/work/classes" "$OUT/work/WorkStyle.kt" 2>&1 | grep -v JAVA_TOOL || true
java -cp "$CP:$OUT/work/classes" com.programmesport.adaptive.WorkStyleDump "$OUT/work/styles" | grep -v JAVA_TOOL
node "$H/validate_style.mjs" "$OUT"/v2/v2-*.json "$OUT"/work/styles/work-*.json | tee "$OUT/validation.txt"
"$SRC/tools/v2/harness.sh" run com.programmesport.map.StyleLintCli "$OUT"/v2/v2-*.json "$OUT"/work/styles/work-*.json | grep -v JAVA_TOOL | tee -a "$OUT/validation.txt"
for s in "$OUT"/v2/v2-light.json "$OUT"/v2/v2-dark.json "$OUT"/work/styles/work-online-ign.json; do
  node "$H/render.mjs" "$s" "$OUT/v2/camera.json" "${s%.json}.png" | tee -a "$OUT/render.txt"
done
echo "Laboratoire terminé : $OUT"
