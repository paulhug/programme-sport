#!/usr/bin/env bash
set -euo pipefail
available_kib=$(df -Pk /workspace | awk 'NR==2 {print $4}')
if (( available_kib < 1572864 )); then
 echo "INFRA_INSUFFICIENT_SPACE_${available_kib}"
 exit 70
fi
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
exec bash /tmp/d36-cw044-reception-fix-gradle.sh \
 :engine-core:test \
 --tests com.programmesport.chemin.c4.CheminVoiceTest \
 --tests com.programmesport.chemin.c4.CheminRevisionVoiceTest \
 --tests com.programmesport.chemin.c4.CheminVoiceContractTest.summaryDoesNotForwardDatesLoadsAndPacesThroughFreeTextFields \
 --tests com.programmesport.OfflineCheminTest \
 --tests com.programmesport.AssistantTurnRunnerTest \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.CheminToolContractTest.moreThanSixteenActiveAmbitionsAreNotSilentlyClaimedAsOneCompleteProject \
 --tests com.programmesport.adaptive.CheminToolContractTest.staleNonNullConfigurationDoesNotFallBackToAnInferredRunningProtocol \
 --tests com.programmesport.adaptive.CheminToolContractTest.ordinaryReadOnlyCompositionReturnsNoActionAndDoesNotMutateTheSnapshot \
 --tests com.programmesport.adaptive.PourquoiCheminToolContractTest \
 -PrequireSamsungSdk=true --continue
