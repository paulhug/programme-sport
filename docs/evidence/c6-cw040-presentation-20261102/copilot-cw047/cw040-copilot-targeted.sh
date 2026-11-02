#!/usr/bin/env bash
set -euo pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/cw040-copilot-preflight.sh \
 :experience-2027:test \
 --tests com.programmesport.experience.ambition.AmbitionAtelierSceneTest.measuredFortySecondsRetainsNatureDateSourceWithoutCallingItReadiness \
 --tests com.programmesport.experience.ambition.AmbitionAtelierSceneTest.estimationAndDeclarationKeepTheirNatureInsteadOfBecomingMeasured \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.AmbitionDetail2027JourneyTest.realCurrentPathOpensTheExactPlanAndProofKeepsItsMeasuredNature \
 --tests com.programmesport.adaptive.AmbitionDetail2027JourneyTest.revisionKeepsOneGuaranteeBelowTheDecisionAndDoesNotConfirmOnOpening \
 --tests com.programmesport.adaptive.AmbitionPlacement2027JourneyTest.autumnOverlapRequiresThePersonsExplicitOffsetWithoutPickingTheFirstOccurrence \
 --init-script /tmp/glm-progress-test-memory.init.gradle \
 -Dorg.gradle.jvmargs=-Xmx1536m > /tmp/cw040-copilot-targeted.log 2>&1
