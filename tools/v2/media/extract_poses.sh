#!/bin/bash
# Extraction EN LECTURE SEULE des poses d'exercices de Work (chantier H).
#
#   tools/v2/media/extract_poses.sh [ref-work] [sortie.json]
#
# Les croquis de Work sont du code Kotlin (ExerciseDetails.kt, CatalogueSketches.kt,
# MoreSketches.kt) qui dépend de `androidx.compose.ui.geometry.Offset`. On les COMPILE tels quels,
# à la référence demandée, avec un substitut minimal d'Offset (x, y et opérateurs), puis on écrit
# chaque séquence en JSON. Aucune pose n'est retapée à la main ni modifiée : si Work change un
# croquis, une nouvelle extraction le reflète. Rien n'est écrit dans le dépôt hors de la sortie.
set -e
H="$(cd "$(dirname "$0")" && pwd)"
SRC="$(cd "$H/../../.." && pwd)"
REF="${1:-origin/chatgpt/samsung-health-android-043}"
SHA=$(git -C "$SRC" rev-parse --verify "$REF^{commit}")
OUTJSON="${2:-$SRC/tools/v2/.out/work-poses-${SHA:0:7}.json}"
BASE="$SRC/tools/v2/.out/poses-${SHA:0:7}"
mkdir -p "$BASE"
[ -d "$BASE/tree" ] && mv "$BASE/tree" "$BASE/tree.old.$$"
mkdir -p "$BASE/tree/tools/v2" "$BASE/tree/tools/local-jvm-harness" "$BASE/sketch"
git -C "$SRC" archive "$SHA" domain-model content | tar -x -C "$BASE/tree"
cp "$SRC/tools/v2/harness.sh" "$BASE/tree/tools/v2/"
ln -s "$SRC/tools/local-jvm-harness/libs" "$BASE/tree/tools/local-jvm-harness/libs"
V2_HARNESS_OUT="$BASE/out" "$BASE/tree/tools/v2/harness.sh" build > "$BASE/build.log" 2>&1 || { cat "$BASE/build.log"; exit 1; }

A=app-ui/src/main/kotlin/com/programmesport/adaptive
git -C "$SRC" show "$SHA:$A/CatalogueSketches.kt" > "$BASE/sketch/CatalogueSketches.kt"
git -C "$SRC" show "$SHA:$A/MoreSketches.kt" > "$BASE/sketch/MoreSketches.kt"
# Dans ExerciseDetails.kt, seulement les déclarations de données des croquis (types, p(), pose(),
# standing, BaseSketches, ExerciseSketches) : de `data class SketchPose(` jusqu'à `ExerciseSketches`.
git -C "$SRC" show "$SHA:$A/ExerciseDetails.kt" | python3 -c '
import sys, re
text = sys.stdin.read()
start = text.index("data class SketchPose(")
end_marker = re.search(r"val ExerciseSketches: Map<String, ExerciseSketch> =\s*\n\s*completeSketches\([^\n]*\)\n", text)
assert end_marker, "déclaration ExerciseSketches introuvable"
imports = "\n".join(l for l in text.splitlines() if l.startswith("import androidx.compose.ui.geometry.") or l.startswith("import com.programmesport."))
print("package com.programmesport.adaptive\n\n" + imports + "\n\n" + text[start:end_marker.end()])
' > "$BASE/sketch/SketchData.kt"
cat > "$BASE/sketch/OffsetStub.kt" <<'EOF'
package androidx.compose.ui.geometry

/** Substitut minimal d'Offset pour compiler les croquis de Work hors Android (extraction seulement). */
data class Offset(val x: Float, val y: Float) {
    operator fun plus(o: Offset) = Offset(x + o.x, y + o.y)
    operator fun minus(o: Offset) = Offset(x - o.x, y - o.y)
    operator fun times(k: Float) = Offset(x * k, y * k)
    operator fun div(k: Float) = Offset(x / k, y / k)
    operator fun unaryMinus() = Offset(-x, -y)
    fun getDistance() = kotlin.math.sqrt(x * x + y * y)
    companion object { val Zero = Offset(0f, 0f) }
}
EOF
cat > "$BASE/sketch/Dump.kt" <<'EOF'
package com.programmesport.adaptive

import androidx.compose.ui.geometry.Offset
import java.io.File

fun main(args: Array<String>) {
    fun o(p: Offset) = "[${p.x},${p.y}]"
    fun q(s: String?) = if (s == null) "null" else "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
    fun pose(p: SketchPose) = "{\"head\":${o(p.head)},\"shoulder\":${o(p.shoulder)},\"hip\":${o(p.hip)},\"elbow\":${o(p.elbow)},\"hand\":${o(p.hand)}," +
        "\"knee\":${o(p.knee)},\"foot\":${o(p.foot)},\"otherElbow\":${o(p.otherElbow)},\"otherHand\":${o(p.otherHand)},\"otherKnee\":${o(p.otherKnee)},\"otherFoot\":${o(p.otherFoot)}}"
    val body = ExerciseSketches.toSortedMap().entries.joinToString(",\n") { (id, s) ->
        "  ${q(id)}: {\"view\":${q(s.view)},\"backdrop\":${q(s.backdrop)},\"cue\":${q(s.cue)},\"explicitFrames\":${s.frames.isNotEmpty()},\"frames\":[" +
            s.sequence.joinToString(",") { f -> "{\"text\":${q(f.text)},\"apparatus\":${q(f.apparatus)},\"pose\":${pose(f.pose)}}" } + "]}"
    }
    File(args[1]).writeText("{\n\"source\": ${q(args[0])},\n\"exercises\": {\n$body\n}\n}\n")
    println("${ExerciseSketches.size} séquences extraites de ${args[0]}")
}
EOF
L="$SRC/tools/local-jvm-harness/libs"
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
CP="$DEPS$BASE/out/domain-model:$BASE/out/content:$BASE/tree/content/src/main/resources"
rm -rf "$BASE/classes"
java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -jvm-target 17 -nowarn -module-name app-ui \
  -cp "$CP" -d "$BASE/classes" "$BASE/sketch" 2>&1 | grep -v JAVA_TOOL_OPTIONS | grep -E "error" && { echo "EXTRACTION IMPOSSIBLE à ${SHA:0:7}"; exit 1; }
mkdir -p "$(dirname "$OUTJSON")"
java -cp "$CP:$BASE/classes" com.programmesport.adaptive.DumpKt "$SHA" "$OUTJSON" 2>&1 | grep -v JAVA_TOOL_OPTIONS
echo "$OUTJSON"
