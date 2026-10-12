#!/bin/bash
# Runs the JUnit suites of the pure-Kotlin modules locally (no Gradle, no Android SDK).
set -e
H="$(cd "$(dirname "$0")" && pwd)"; SRC="$(cd "$H/../.." && pwd)"; L=$H/libs; OUT=$H/out
CP="$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-*.jar $L/kotlinx-coroutines-*.jar $L/annotations-*.jar $L/junit-*.jar $L/hamcrest-*.jar | tr '\n' ':')$OUT/domain-model:$OUT/content:$OUT/engine-core:$OUT/content-test:$OUT/engine-core-test:$SRC/content/src/main/resources:$SRC/engine-core/src/main/resources:$SRC/engine-core/src/test/resources:$SRC/content/src/test/resources:$SRC/docs/evidence/assistant-benchmark"
CLASSES=$(cd $OUT/engine-core-test && find . -name '*Test.class' ! -name '*$*' | sed 's|^\./||;s|\.class$||;s|/|.|g')
CLASSES="$CLASSES $(cd $OUT/content-test && find . -name '*Test.class' ! -name '*$*' | sed 's|^\./||;s|\.class$||;s|/|.|g')"
java -cp "$CP" org.junit.runner.JUnitCore $CLASSES 2>&1 | grep -v JAVA_TOOL_OPTIONS
