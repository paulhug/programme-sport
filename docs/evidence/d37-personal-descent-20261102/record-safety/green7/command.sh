#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import shutil,sys
free=shutil.disk_usage('/workspace').free
print(f'Preflight free={free}; required=1610612736',flush=True)
if free < 1610612736: sys.exit(75)
PY
exec bash /tmp/receive-d37-personal-descent-gradle.sh :engine-core:test --tests com.programmesport.PersonalBenchmarkRecordSafetyTest --tests com.programmesport.chemin.c5.D37PersonalDescentTest.sameExactPersonalTupleComparesOnlyObservedTimesWithoutCreatingTrainingFacts :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D37ManualBenchmarkJourneyTest.dryWeatherChoiceHasATalkBackLabelAndOneToggleActionForTheWholeRow --tests com.programmesport.adaptive.D37ManualBenchmarkJourneyTest.explicitPersonalFormReviewsConfirmsAndReopensOneExactCanonicalTimeWhileLegacyBytesStayIntact --continue --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m
