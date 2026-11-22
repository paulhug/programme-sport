#!/usr/bin/env bash
set -euo pipefail
cd /workspace/chemin-c4-c
python3 - <<'PY'
import shutil
available=shutil.disk_usage('/workspace').free
print(f'Locked disk preflight: {available} bytes free',flush=True)
if available < 1536*1024*1024:
    raise SystemExit('Less than 1.5 GiB free; no Gradle started')
PY
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
exec /tmp/ambition-placement-ui-gradle.sh :engine-core:test \
 --tests com.programmesport.chemin.c5.PersonalHyroxDeclarationAdapterTest.canonicalPersonalSequenceFlowsThroughTheActualOfferC4AndHeldWithExactSolverBytes \
 --tests com.programmesport.chemin.c5.PersonalHyroxDeclarationAdapterTest.captureTheActualQualifiedV1HeldForTheCompatibilityCounterproof \
 --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m \
 -PrequireSamsungSdk=true
