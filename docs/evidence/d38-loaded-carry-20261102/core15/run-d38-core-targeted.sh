#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import shutil,sys
free=shutil.disk_usage('/workspace').free
print(f'Preflight workspace free bytes={free}; required=1610612736',flush=True)
if free < 1610612736:
    print('Disk preflight refused; no Gradle started.',flush=True)
    sys.exit(75)
PY
exec bash /tmp/receive-d38-gradle.sh :engine-core:test --tests com.programmesport.LoadedWalkProgramsTest --tests com.programmesport.RaceKitRunTest --tests 'com.programmesport.MultisportOnDemandTest.first walk session without history is prudent complete and real' --tests 'com.programmesport.MultisportOnDemandTest.walk is bounded by demonstrated level not artificially inflated' --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m
