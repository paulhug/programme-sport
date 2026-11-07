#!/bin/bash
# Imprime les trois journées types (EXEMPLES.md) avec le classpath du banc local.
set -e
H="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$(cd "$H/.." && pwd)"
L=$SRC/tools/local-jvm-harness/libs
OUT=$SRC/tools/v2/.out
CP="$L/kotlin-stdlib-2.4.20.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/annotations-26.0.2.jar:$OUT/domain-model:$OUT/physiology-v2:$OUT/physiology-v2-test"
java -Dstdout.encoding=UTF-8 -cp "$CP" com.programmesport.physiology.ExamplesDemo
