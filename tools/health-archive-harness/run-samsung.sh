#!/usr/bin/env bash
# Independent JVM harness; Android optionally includes the same sources with SAMSUNG_SDK_AAR.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
: "${SAMSUNG_SDK_ZIP:?Set SAMSUNG_SDK_ZIP to the supplied official SDK ZIP outside the repository}"
OUT="${SAMSUNG_HARNESS_OUT:-/tmp/programme-sport-samsung-sdk-1.1.0}"
BASE="${HEALTH_HARNESS_OUT:-/tmp/programme-sport-health-harness}"
LIB="$ROOT/tools/local-jvm-harness/libs"
STUBS="${ANDROID_TEST_STUBS:-/tmp/hc-api/android-test-stubs.jar}"
python3 "$ROOT/tools/health-archive-harness/prepare_samsung.py"
"$ROOT/tools/health-archive-harness/run.sh"
COMPILER=$(find "$LIB" -maxdepth 1 -name '*.jar' -printf '%p:')
DEPS="$LIB/kotlin-stdlib-2.4.20.jar:$LIB/kotlinx-serialization-core-jvm-1.9.0.jar:$LIB/kotlinx-serialization-json-jvm-1.9.0.jar:$LIB/annotations-26.0.2.jar:$LIB/kotlinx-coroutines-core-jvm-1.10.2.jar:$BASE/domain.jar:$BASE/connectors.jar:$BASE/local.jar:$STUBS:$OUT/classes.jar:$OUT/gson-2.13.2.jar:$OUT/kotlin-parcelize-runtime-2.4.20.jar"
compile() {
 java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -jvm-target 17 "$@"
}
compile -cp "$DEPS" -d "$OUT/adapter.jar" "$ROOT/connectors/src/samsungHealth/kotlin"
TESTCP="$DEPS:$OUT/adapter.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile -cp "$TESTCP" -d "$OUT/tests.jar" "$ROOT/connectors/src/samsungHealthTest/kotlin"
java -cp "$TESTCP:$OUT/tests.jar" org.junit.runner.JUnitCore \
 com.programmesport.healtharchive.samsung.SamsungSdkMappingTest \
 com.programmesport.healtharchive.samsung.SamsungSdkReaderTest
