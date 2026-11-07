#!/bin/bash
# Exécute les tests de physiology-v2 avec les COMMANDES EXACTES de tools/v2/harness.sh
# (fonctions tests() et run_tests(), mêmes jars, mêmes options), pour ce module seul.
#
# Pourquoi ce script : `tools/v2/harness.sh test` compile d'abord les tests de TOUS les
# modules V2 et la compilation de experience-2027 échoue sur la branche (défaut
# préexistant, PedagogyTest.kt référence com.programmesport.visual, absente de ses
# dépendances de banc) — avant d'atteindre les tests de physiology-v2. Ce script
# n'outrepasse rien : le `main` de physiology-v2 doit déjà être compilé par le banc
# officiel (`tools/v2/harness.sh build` le fait avant l'échec), et les lignes ci-dessous
# reproduisent la compilation et l'exécution JUnit de ce seul module.
set -e
H="$(cd "$(dirname "$0")/../tools" && pwd)"
SRC="$(cd "$H/.." && pwd)"
L=$SRC/tools/local-jvm-harness/libs
OUT=$SRC/tools/v2/.out
[ -s "$L/kotlin-compiler-embeddable-2.4.20.jar" ] || { echo "Jars absents : lancer tools/local-jvm-harness/fetch.sh"; exit 1; }
[ -f "$OUT/physiology-v2/.stamp" ] || { echo "Compiler d'abord le banc : tools/v2/harness.sh build (main:physiology-v2)"; exit 1; }
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
TESTDEPS="$DEPS$L/junit-4.13.2.jar:$L/hamcrest-core-1.3.jar:"
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
kc() { java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -Xplugin="$L/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar" \
        -no-stdlib -jvm-target 17 -nowarn "$@" 2>&1 | grep -v 'JAVA_TOOL_OPTIONS' || true; }
fail_on_error() {
  if grep -q '^\(.*\)error:\|Could not find or load main class\|^Error:' "$1"; then cat "$1"; echo "BUILD FAILED"; exit 1; fi
}
echo "== test:physiology-v2 =="
rm -rf $OUT/physiology-v2-test
kc -cp "$TESTDEPS$OUT/domain-model:$OUT/engine-core:$OUT/physiology-v2" -d $OUT/physiology-v2-test -module-name physiology-v2 -Xfriend-paths=$OUT/physiology-v2 $SRC/physiology-v2/src/test/kotlin > $OUT/.log-physiology 2>&1
fail_on_error $OUT/.log-physiology
[ -n "$(find "$OUT/physiology-v2-test" -name '*.class' -print -quit 2>/dev/null)" ] || { echo "Aucune classe dans $OUT/physiology-v2-test"; echo "BUILD FAILED"; exit 1; }
CP="$TESTDEPS$OUT/domain-model:$OUT/engine-core:$OUT/physiology-v2:$OUT/physiology-v2-test"
CLASSES="$(cd $OUT/physiology-v2-test && find . -name '*Test.class' ! -name '*$*' | sed 's|^\./||;s|\.class$||;s|/|.|g')"
java -Dstdout.encoding=UTF-8 -cp "$CP" org.junit.runner.JUnitCore $CLASSES 2>&1 | grep -v JAVA_TOOL_OPTIONS
