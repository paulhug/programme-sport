#!/usr/bin/env bash
set -euo pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/cw040-copilot-preflight.sh \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.AmbitionPlacement2027JourneyTest.autumnOverlapRequiresThePersonsExplicitOffsetWithoutPickingTheFirstOccurrence \
 --init-script /tmp/glm-progress-test-memory.init.gradle \
 -Dorg.gradle.jvmargs=-Xmx1536m > /tmp/cw040-copilot-dst-only.log 2>&1
