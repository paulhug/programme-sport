#!/usr/bin/env bash
# Official artifacts only. No Samsung SDK download, credentials, or license acceptance.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
"$ROOT/tools/local-jvm-harness/fetch.sh"
mkdir -p /tmp/hc-api
curl --fail --location --proto '=https' --tlsv1.2 \
 https://dl.google.com/dl/android/maven2/androidx/health/connect/connect-client/1.1.0/connect-client-1.1.0.aar \
 -o /tmp/connect-client-1.1.0.aar
curl --fail --location --proto '=https' --tlsv1.2 \
 https://repo.maven.apache.org/maven2/com/google/android/android/4.1.1.4/android-4.1.1.4.jar \
 -o /tmp/hc-api/android-test-stubs.jar
# run.sh checks the Health Connect artifact against gradle/verification-metadata.xml.
python3 - <<'PY'
import hashlib,pathlib
p=pathlib.Path('/tmp/hc-api/android-test-stubs.jar')
assert hashlib.sha256(p.read_bytes()).hexdigest()=='84072541cbb711eff89f7277100ff854929a446dba7ceb1b195c340e0b4fd3cb'
PY
