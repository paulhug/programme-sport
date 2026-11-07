#!/bin/bash
# Banc local des modules V2 de Claude (liste V2_MODULES ci-dessous), sans Gradle ni SDK.
#
# Même principe et même strictesse que tools/local-jvm-harness (dont il réutilise les jars, à
# télécharger une fois avec tools/local-jvm-harness/fetch.sh) : le classpath de chaque module est
# EXACTEMENT celui que déclare son build.gradle.kts, frontières de module et -Xfriend-paths
# compris. Les modules de Work (domain-model, content, engine-core) ne sont compilés ici que pour
# servir de dépendances ; leurs propres tests restent l'affaire du banc de Work.
#
#   tools/v2/harness.sh build   # compile (incrémental par module ; CLEAN=1 pour tout refaire)
#   tools/v2/harness.sh test    # compile puis exécute les suites JUnit des modules V2 (ONLY=<module> pour un seul)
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
# Modules V2 : nom | dépendances de compilation (sorties de modules) | dépendances de test.
# Ce sont les classpaths des build.gradle.kts, rien de plus.
V2_MODULES="
anatomy-v2|domain-model|domain-model content anatomy-v2
exercise-media-v2|domain-model anatomy-v2|domain-model content anatomy-v2 exercise-media-v2
map-v2|domain-model|domain-model engine-core map-v2
navigation-v2|domain-model map-v2|domain-model engine-core map-v2 navigation-v2
route-export-v2|domain-model map-v2|domain-model engine-core map-v2 route-export-v2
media-factory-v2|domain-model anatomy-v2 exercise-media-v2|domain-model content anatomy-v2 exercise-media-v2 media-factory-v2
exercise-visual-2027|domain-model anatomy-v2|domain-model content anatomy-v2 exercise-visual-2027
route-safety-v2|domain-model map-v2|domain-model engine-core map-v2 route-safety-v2
editorial-2027||editorial-2027
experience-2027|domain-model engine-core anatomy-v2 editorial-2027 map-v2 route-safety-v2|domain-model engine-core content anatomy-v2 editorial-2027 map-v2 route-safety-v2 experience-2027
physiology-v2|domain-model engine-core|domain-model engine-core physiology-v2
"
cp_of() { local c="$1"; shift; for d in "$@"; do c="$c$OUT/$d:"; done; echo "$c"; }
v2_names() { echo "$V2_MODULES" | grep -v '^$' | cut -d'|' -f1; }
build() {
  [ "${CLEAN:-0}" = 1 ] && rm -rf $OUT
  mkdir -p $OUT
  main domain-model "$DEPS"
  main content "$DEPS$OUT/domain-model"
  main engine-core "$DEPS$OUT/domain-model"
  echo "$V2_MODULES" | grep -v '^$' | while IFS='|' read -r m deps tdeps; do
    # Une dépendance recompilée invalide la sortie du module.
    for d in $deps; do
      [ -f $OUT/$m/.stamp ] && [ -f $OUT/$d/.stamp ] && [ $OUT/$d/.stamp -nt $OUT/$m/.stamp ] && rm -f $OUT/$m/.stamp
    done
    main $m "$(cp_of "$DEPS" $deps)"
  done
  echo "$V2_MODULES" | grep -v '^$' | while IFS='|' read -r m deps tdeps; do
    tests $m "$(cp_of "$TESTDEPS" $tdeps)"
  done
  echo "BUILD OK"
}
all_cp() {
  local CP="$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/engine-core:$SRC/content/src/main/resources"
  for m in $(v2_names); do CP="$CP:$OUT/$m:$SRC/$m/src/main/resources"; done
  echo "$CP"
}
run_tests() {
  CP="$(all_cp)"
  CLASSES=""
  for m in $(v2_names); do
    [ -d $OUT/$m-test ] || continue
    [ -n "${ONLY:-}" ] && [ "$ONLY" != "$m" ] && continue
    CP="$CP:$OUT/$m-test:$SRC/$m/src/test/resources"
    CLASSES="$CLASSES $(cd $OUT/$m-test && find . -name '*Test.class' ! -name '*$*' | sed 's|^\./||;s|\.class$||;s|/|.|g')"
  done
  java -cp "$CP" org.junit.runner.JUnitCore $CLASSES 2>&1 | grep -v JAVA_TOOL_OPTIONS
}
case "${1:-test}" in
  build) build ;;
  test) build; run_tests ;;
  run) shift; CP="$(all_cp)"; for m in $(v2_names); do CP="$CP:$OUT/$m-test:$SRC/$m/src/test/resources"; done; java -Dstdout.encoding=UTF-8 -cp "$CP" "$@" ;;
  *) echo "usage: $0 build|test|run <MainClass> [args]"; exit 2 ;;
esac
