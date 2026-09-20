#!/bin/bash
# Télécharge depuis Maven Central les jars nécessaires au banc local.
set -e
H="$(cd "$(dirname "$0")" && pwd)"; L=$H/libs; M=https://repo.maven.apache.org/maven2
mkdir -p "$L"; cd "$L"
for p in \
 org/jetbrains/kotlin/kotlin-compiler-embeddable/2.4.20/kotlin-compiler-embeddable-2.4.20.jar \
 org/jetbrains/kotlin/kotlin-serialization-compiler-plugin-embeddable/2.4.20/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar \
 org/jetbrains/kotlin/kotlin-stdlib/2.4.20/kotlin-stdlib-2.4.20.jar \
 org/jetbrains/kotlin/kotlin-script-runtime/2.4.20/kotlin-script-runtime-2.4.20.jar \
 org/jetbrains/kotlin/kotlin-reflect/2.4.20/kotlin-reflect-2.4.20.jar \
 org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar \
 org/jetbrains/kotlinx/kotlinx-serialization-json-jvm/1.9.0/kotlinx-serialization-json-jvm-1.9.0.jar \
 org/jetbrains/kotlinx/kotlinx-serialization-core-jvm/1.9.0/kotlinx-serialization-core-jvm-1.9.0.jar \
 org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.10.2/kotlinx-coroutines-core-jvm-1.10.2.jar \
 junit/junit/4.13.2/junit-4.13.2.jar \
 org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar ; do
  [ -f "$(basename $p)" ] || curl -sS -f -O "$M/$p"
done
echo "Jars prêts dans $L"
