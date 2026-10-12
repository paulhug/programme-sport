#!/usr/bin/env bash
# Tests only the isolated healtharchive namespace against the real, pinned Health Connect AAR.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
LIB="$ROOT/tools/local-jvm-harness/libs"
OUT="${HEALTH_HARNESS_OUT:-/tmp/programme-sport-health-harness}"
AAR="${HEALTH_CONNECT_AAR:-/tmp/connect-client-1.1.0.aar}"
STUBS="${ANDROID_TEST_STUBS:-/tmp/hc-api/android-test-stubs.jar}"
mkdir -p "$OUT"
python3 - "$ROOT" "$AAR" "$OUT" "$STUBS" <<'PY'
import pathlib,sys,hashlib,xml.etree.ElementTree as E,zipfile
root,aar,out,stubs=map(pathlib.Path,sys.argv[1:])
assert hashlib.sha256(stubs.read_bytes()).hexdigest() == '84072541cbb711eff89f7277100ff854929a446dba7ceb1b195c340e0b4fd3cb', 'Android test stubs must match official Maven artifact'
tree=E.parse(root/'gradle/verification-metadata.xml');ns={'v':'https://schema.gradle.org/dependency-verification'}
node=tree.find(".//v:component[@group='androidx.health.connect'][@name='connect-client'][@version='1.1.0']/v:artifact[@name='connect-client-1.1.0.aar']/v:sha256",ns)
assert node is not None and hashlib.sha256(aar.read_bytes()).hexdigest()==node.attrib['value'], 'Official AAR must match repository pin'
(out/'hc.jar').write_bytes(zipfile.ZipFile(aar).read('classes.jar'))
PY
COMPILER=$(find "$LIB" -maxdepth 1 -name '*.jar' -printf '%p:' | sort)
DEPS="$LIB/kotlin-stdlib-2.4.20.jar:$LIB/kotlinx-serialization-core-jvm-1.9.0.jar:$LIB/kotlinx-serialization-json-jvm-1.9.0.jar:$LIB/annotations-26.0.2.jar"
compile() {
 java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
 -Xplugin="$LIB/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar" \
 -no-stdlib -jvm-target 17 "$@"
}
# Distinct outputs enforce public module visibility just as Gradle does.
compile -cp "$DEPS" -d "$OUT/domain.jar" "$ROOT/domain-model/src/main/kotlin/com/programmesport/healtharchive"
compile -cp "$DEPS:$OUT/domain.jar:$OUT/hc.jar:$LIB/kotlinx-coroutines-core-jvm-1.10.2.jar" \
 -d "$OUT/connectors.jar" "$ROOT/connectors/src/main/kotlin/com/programmesport/healtharchive"
compile -cp "$DEPS:$OUT/domain.jar" -d "$OUT/local.jar" "$ROOT/data-local/src/main/kotlin/com/programmesport/healtharchive"
TESTCP="$DEPS:$OUT/domain.jar:$OUT/connectors.jar:$OUT/local.jar:$OUT/hc.jar:$LIB/kotlinx-coroutines-core-jvm-1.10.2.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile -cp "$TESTCP" -d "$OUT/tests.jar" \
 "$ROOT/connectors/src/test/kotlin/com/programmesport/healtharchive" \
 "$ROOT/data-local/src/test/kotlin/com/programmesport/healtharchive"
java -cp "$TESTCP:$OUT/tests.jar:$STUBS" org.junit.runner.JUnitCore \
 com.programmesport.healtharchive.ArchiveMappingTest \
 com.programmesport.healtharchive.ArchiveIngestionTest \
 com.programmesport.healtharchive.ArchiveAnalysisTest \
 com.programmesport.healtharchive.EncryptedArchiveTest \
 com.programmesport.healtharchive.ReviewedHealthPagesTest
