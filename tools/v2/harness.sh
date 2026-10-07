#!/bin/bash
# Banc local des modules V2 de Claude (anatomy-v2, exercise-media-v2, map-v2), sans Gradle ni SDK.
#
# Même principe et même strictesse que tools/local-jvm-harness (dont il réutilise les jars, à
# télécharger une fois avec tools/local-jvm-harness/fetch.sh) : le classpath de chaque module est
# EXACTEMENT celui que déclare son build.gradle.kts, frontières de module et -Xfriend-paths
# compris. Les modules de Work (domain-model, content, engine-core) ne sont compilés ici que pour
# servir de dépendances ; leurs propres tests restent l'affaire du banc de Work.
#
#   tools/v2/harness.sh build   # compile (incrémental par module ; CLEAN=1 pour tout refaire)
#   tools/v2/harness.sh test    # compile puis exécute les suites JUnit des modules V2
set -e
H="$(cd "$(dirname "$0")" && pwd)"
SRC="$(cd "$H/../.." && pwd)"
L=$SRC/tools/local-jvm-harness/libs
OUT=${V2_HARNESS_OUT:-$SRC/tools/v2/.out}
[ -s "$L/kotlin-compiler-embeddable-2.4.20.jar" ] || { echo "Jars absents : lancer tools/local-jvm-harness/fetch.sh"; exit 1; }
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
TESTDEPS="$DEPS$L/junit-4.13.2.jar:$L/hamcrest-core-1.3.jar:"
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
kc() { java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -Xplugin="$L/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar" \
        -no-stdlib -jvm-target 17 -nowarn "$@" 2>&1 | grep -v 'JAVA_TOOL_OPTIONS' || true; }
fail_on_error() {
  if grep -q '^\(.*\)error:\|Could not find or load main class\|^Error:' "$1"; then cat "$1"; echo "BUILD FAILED"; exit 1; fi
}
require_classes() {
  [ -n "$(find "$1" -name '*.class' -print -quit 2>/dev/null)" ] || { echo "Aucune classe dans $1"; echo "BUILD FAILED"; exit 1; }
}
# Recompile un module seulement si l'une de ses sources est plus récente que sa dernière sortie
# (les modules de Work, compilés ici comme simples dépendances, changent rarement pendant un lot).
fresh() { [ -f "$OUT/$1/.stamp" ] && [ -z "$(find "$2" -newer "$OUT/$1/.stamp" -type f -print -quit)" ]; }
main() { # module, classpath
  if [ -z "$(find "$SRC/$1/src/main/kotlin" -name '*.kt' -print -quit 2>/dev/null)" ]; then echo "== main:$1 (aucune source) =="; mkdir -p $OUT/$1; return 0; fi
  if fresh $1 $SRC/$1/src/main; then echo "== main:$1 (à jour) =="; return 0; fi
  echo "== main:$1 =="
  rm -rf $OUT/$1
  kc -cp "$2" -d $OUT/$1 -module-name $1 $SRC/$1/src/main/kotlin > $OUT/.log 2>&1
  fail_on_error $OUT/.log; require_classes $OUT/$1; touch $OUT/$1/.stamp
}
tests() { # module, classpath
  [ -n "$(find "$SRC/$1/src/test/kotlin" -name '*.kt' -print -quit 2>/dev/null)" ] || return 0
  echo "== test:$1 =="
  rm -rf $OUT/$1-test
  kc -cp "$2" -d $OUT/$1-test -module-name $1 -Xfriend-paths=$OUT/$1 $SRC/$1/src/test/kotlin > $OUT/.log 2>&1
  fail_on_error $OUT/.log; require_classes $OUT/$1-test
}
build() {
  [ "${CLEAN:-0}" = 1 ] && rm -rf $OUT
  mkdir -p $OUT
  main domain-model "$DEPS"
  main content "$DEPS$OUT/domain-model"
  main engine-core "$DEPS$OUT/domain-model"
  # Classpaths V2 : ceux des build.gradle.kts, rien de plus.
  # Un module V2 dépend d'un module recompilé : sa sortie doit être refaite aussi.
  for m in anatomy-v2 exercise-media-v2 map-v2; do
    [ -f $OUT/$m/.stamp ] && [ -n "$(find $OUT/domain-model/.stamp $OUT/anatomy-v2/.stamp -newer $OUT/$m/.stamp 2>/dev/null)" ] && rm -f $OUT/$m/.stamp
  done
  main anatomy-v2 "$DEPS$OUT/domain-model"
  main exercise-media-v2 "$DEPS$OUT/domain-model:$OUT/anatomy-v2"
  main map-v2 "$DEPS$OUT/domain-model"
  R=$SRC/anatomy-v2/src/main/resources:$SRC/exercise-media-v2/src/main/resources:$SRC/map-v2/src/main/resources
  tests anatomy-v2 "$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/anatomy-v2"
  tests exercise-media-v2 "$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/anatomy-v2:$OUT/exercise-media-v2"
  tests map-v2 "$TESTDEPS$OUT/domain-model:$OUT/engine-core:$OUT/map-v2"
  echo "BUILD OK"
}
run_tests() {
  CP="$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/engine-core:$OUT/anatomy-v2:$OUT/exercise-media-v2:$OUT/map-v2"
  CP="$CP:$SRC/content/src/main/resources:$SRC/anatomy-v2/src/main/resources:$SRC/exercise-media-v2/src/main/resources:$SRC/map-v2/src/main/resources"
  CLASSES=""
  for m in anatomy-v2 exercise-media-v2 map-v2; do
    [ -d $OUT/$m-test ] || continue
    CP="$CP:$OUT/$m-test:$SRC/$m/src/test/resources"
    CLASSES="$CLASSES $(cd $OUT/$m-test && find . -name '*Test.class' ! -name '*$*' | sed 's|^\./||;s|\.class$||;s|/|.|g')"
  done
  java -cp "$CP" org.junit.runner.JUnitCore $CLASSES 2>&1 | grep -v JAVA_TOOL_OPTIONS
}
case "${1:-test}" in
  build) build ;;
  test) build; run_tests ;;
  run) shift; CP="$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/engine-core:$OUT/anatomy-v2:$OUT/exercise-media-v2:$OUT/map-v2:$SRC/content/src/main/resources:$SRC/anatomy-v2/src/main/resources:$SRC/exercise-media-v2/src/main/resources:$SRC/map-v2/src/main/resources:$OUT/anatomy-v2-test:$OUT/exercise-media-v2-test:$OUT/map-v2-test"; java -cp "$CP" "$@" ;;
  *) echo "usage: $0 build|test|run <MainClass> [args]"; exit 2 ;;
esac
