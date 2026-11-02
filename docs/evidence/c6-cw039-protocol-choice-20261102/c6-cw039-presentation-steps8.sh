#!/bin/bash
set -o pipefail
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.AmbitionProtocol2027JourneyTest.aKnownChoiceCanBeEditedAndBecomesUnknownWithoutLosingItsQuestionAtTwoHundredPercent --tests com.programmesport.adaptive.AmbitionProtocol2027JourneyTest.threeUsefulQuestionsReplaceLegacyRowsAndLockedGoalModeRemainsReadableAtTwoHundredPercent -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 2>&1 | tee /tmp/c6-cw039-presentation34-run8.log
run_status=${PIPESTATUS[0]}
python3 /tmp/c6-cw039-preserve-presentation8.py sdk34-run8
if [ "$run_status" -ne 0 ]; then exit "$run_status"; fi
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.CW039ProtocolChoiceApplicationJourneyTest -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 2>&1 | tee /tmp/c6-cw039-main36-run8.log
run_status=${PIPESTATUS[0]}
python3 /tmp/c6-cw039-preserve-presentation8.py main36-run8
exit "$run_status"
