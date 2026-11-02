#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import shutil,sys
free=shutil.disk_usage('/workspace').free
print(f'Preflight free={free}; required=1610612736',flush=True)
if free < 1610612736: sys.exit(75)
PY
exec bash /tmp/receive-d38-gradle.sh :domain-model:test --tests com.programmesport.D38ManualConditionsTest --tests com.programmesport.ManualProtocolConditionsTest :content:test --tests com.programmesport.D38LoadedWalkContentTest :engine-core:test --tests com.programmesport.chemin.c5.D38PersonalLoadedWalkTest --tests com.programmesport.chemin.c5.D37PersonalDescentTest.oldD35TypedMeasurementsRemainAdmissibleWithoutNewPersonalFields :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D38ManualBenchmarkControllerTest --tests com.programmesport.adaptive.D38ManualBenchmarkJourneyTest --tests com.programmesport.adaptive.D37ManualBenchmarkControllerTest.missingPersonalConditionsNeverBecomeDefaultsAndNeverProduceAWrite --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m
