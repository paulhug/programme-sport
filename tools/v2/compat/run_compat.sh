#!/bin/bash
# Laboratoire de compatibilité Claude ↔ Work (chantier I). LECTURE SEULE sur Work.
#
#   tools/v2/compat/run_compat.sh [ref-work]     # défaut : origin/chatgpt/samsung-health-android-043
#
# 1. extrait domain-model, content, engine-core (et les ressources du trek public) de Work à `ref` ;
# 2. y recompile et teste TOUS les modules V2 de Claude (arbre de travail courant) ;
# 3. compile les adaptateurs candidats (tools/v2/compat/adapters) contre les VRAIS types de Work
#    et lance les comparaisons (tools/v2/compat/bench) ;
# 4. fusion à blanc (`git merge-tree`, rien n'est écrit) ;
# 5. contrôle de qualité visuelle sur `ref`.
# Rien n'est poussé, rien n'est écrit dans la branche Work. Sorties sous tools/v2/.out/compat-<sha>.
set -e
H="$(cd "$(dirname "$0")" && pwd)"
SRC="$(cd "$H/../../.." && pwd)"
REF="${1:-origin/chatgpt/samsung-health-android-043}"
SHA=$(git -C "$SRC" rev-parse --verify "$REF^{commit}")
SHORT=${SHA:0:7}
BASE="$SRC/tools/v2/.out/compat-$SHORT"
TREE="$BASE/tree"
OUT="$BASE/out"
mkdir -p "$BASE"
[ -d "$TREE" ] && mv "$TREE" "$BASE/tree.old.$$"
mkdir -p "$TREE/tools/v2" "$TREE/tools/local-jvm-harness"
echo "== Work $SHORT ($(git -C "$SRC" log -1 --format=%ci "$SHA")) =="
git -C "$SRC" archive "$SHA" domain-model content engine-core connectors/src/test/resources | tar -x -C "$TREE"
for m in $(grep -E '^[a-z0-9-]+-(v2|2027)\|' "$SRC/tools/v2/harness.sh" | cut -d'|' -f1); do
  [ -d "$SRC/$m" ] || continue
  mkdir -p "$TREE/$m" && (cd "$SRC/$m" && tar --exclude=build -cf - .) | tar -x -C "$TREE/$m"
done
cp "$SRC/tools/v2/harness.sh" "$TREE/tools/v2/"
ln -s "$SRC/tools/local-jvm-harness/libs" "$TREE/tools/local-jvm-harness/libs"

echo "== 2. Modules V2 contre domain-model/content/engine-core de Work =="
V2_HARNESS_OUT="$OUT" "$TREE/tools/v2/harness.sh" test 2>&1 | grep -E "^(OK|FAILURES|Tests run|BUILD|.*error:)" || true

echo "== 3. Adaptateurs candidats et comparaisons (types réels de Work) =="
L="$SRC/tools/local-jvm-harness/libs"
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
CP="$DEPS$OUT/domain-model:$OUT/content:$OUT/engine-core"
for m in $(grep -E '^[a-z0-9-]+-(v2|2027)\|' "$SRC/tools/v2/harness.sh" | cut -d'|' -f1); do CP="$CP:$OUT/$m:$OUT/$m-test:$TREE/$m/src/main/resources"; done
rm -rf "$BASE/adapters"
java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -jvm-target 17 -nowarn \
  -cp "$CP" -d "$BASE/adapters" "$H/adapters" "$H/bench" > "$BASE/adapters.log" 2>&1 || true
if grep -q "error:" "$BASE/adapters.log"; then grep "error:" "$BASE/adapters.log"; echo "ADAPTATEURS : NE COMPILENT PAS contre $SHORT"; else echo "ADAPTATEURS : compilent contre $SHORT"; fi
for main in $(cd "$H/bench" && ls *.kt | sed 's/\.kt$//'); do
  pkg=$(grep -m1 '^package ' "$H/bench/$main.kt" | sed 's/package //')
  (cd "$TREE" && java -Dstdout.encoding=UTF-8 -cp "$CP:$BASE/adapters" "$pkg.$main" 2>&1 | grep -v JAVA_TOOL_OPTIONS) || echo "comparaison $main : échec"
done

echo "== 4. Fusion à blanc (aucune écriture) =="
if MT=$(git -C "$SRC" merge-tree --write-tree --name-only HEAD "$SHA" 2>&1); then echo "aucun conflit ($(echo "$MT" | head -1 | cut -c1-12))"
else echo "CONFLITS :"; echo "$MT" | sed -n '2,40p'; fi

echo "== 5. Contrôle de qualité visuelle sur $SHORT =="
python3 "$SRC/tools/v2/quality/gate.py" --ref "$SHA" | tail -12
