#!/bin/bash
set -o pipefail
cd /workspace/c6-cw044-owner-hunks || exit 1
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_USER_HOME=/workspace/sport-android-user
export PATH=/workspace/sport-toolchain/java17/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.CW039ProtocolChoiceApplicationJourneyTest.anExplicitMeasuredManualSquatIsSummarizedWithoutInventingAPrescriptionAndSurvivesAdoption -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 

task_status=$?
mkdir -p /tmp/c6-cw039-assembled-main1-run9-evidence
cp app-ui/build/test-results/testDebugUnitTest/TEST-com.programmesport.adaptive.CW039ProtocolChoiceApplicationJourneyTest.xml /tmp/c6-cw039-assembled-main1-run9-evidence/
exit "$task_status"
