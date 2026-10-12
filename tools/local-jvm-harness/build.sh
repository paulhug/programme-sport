#!/bin/bash
# Local JVM-only build+test of the pure-Kotlin modules (domain-model, content, engine-core).
# Android modules cannot be built here: dl.google.com is blocked by this environment's egress policy.
# Module boundaries and -Xfriend-paths mirror what Gradle does, so `internal` visibility and
# cross-module smart-cast rules behave exactly as in CI.
set -e
H="$(cd "$(dirname "$0")" && pwd)"
SRC="$(cd "$H/../.." && pwd)"
L=$H/libs
OUT=$H/out
# Exactly what the Gradle modules declare: kotlin-stdlib + kotlinx-serialization, and NOTHING
# else. Coroutines are deliberately absent — domain-model, content and engine-core do not depend
# on them, and putting them here once let an undeclared reference compile locally while the real
# build rejected it (signed build 35510192339).
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/annotations-*.jar | tr '\n' ':')
TESTDEPS="$DEPS$L/junit-4.13.2.jar:$L/hamcrest-core-1.3.jar:"
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
kc() { java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -Xplugin="$L/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar" \
        -no-stdlib -jvm-target 17 -nowarn "$@" 2>&1 | grep -v 'JAVA_TOOL_OPTIONS' || true; }
# « error: » pour une erreur de compilation ; « Error: Could not find or load main class » quand le
# compilateur lui-même n'a pas démarré (jar absent ou tronqué). Le second cas affichait « BUILD OK »
# sans avoir rien compilé — constaté en CI le 2 octobre 2026 : un banc qui se déclare vert sans
# avoir travaillé est pire qu'un banc rouge.
fail_on_error() {
  if grep -q '^\(.*\)error:\|Could not find or load main class\|^Error:' "$1"; then cat "$1"; echo "BUILD FAILED"; exit 1; fi
}
require_classes() {
  if [ -z "$(find "$1" -name '*.class' -print -quit 2>/dev/null)" ]; then
    echo "Aucune classe produite dans $1 : le compilateur n'a pas travaillé."; echo "BUILD FAILED"; exit 1
  fi
}

rm -rf $OUT && mkdir -p $OUT
for m in domain-model content engine-core; do
  case $m in
    domain-model) mcp="$DEPS";;
    content)      mcp="$DEPS$OUT/domain-model";;
    engine-core)  mcp="$DEPS$OUT/domain-model";;
  esac
  echo "== main:$m =="
  kc -cp "$mcp" -d $OUT/$m -module-name $m $SRC/$m/src/main/kotlin > $H/.log 2>&1
  fail_on_error $H/.log
  require_classes $OUT/$m
done
for m in content engine-core; do
  [ -d "$SRC/$m/src/test/kotlin" ] || continue
  echo "== test:$m =="
  kc -cp "$TESTDEPS$OUT/domain-model:$OUT/content:$OUT/engine-core" -d $OUT/$m-test \
     -module-name $m -Xfriend-paths=$OUT/$m $SRC/$m/src/test/kotlin > $H/.log 2>&1
  fail_on_error $H/.log
  require_classes $OUT/$m-test
done
echo "BUILD OK"
