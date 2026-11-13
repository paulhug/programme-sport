#!/bin/bash
set -o pipefail
cd /workspace/ambition-c7-integration || exit 1
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_USER_HOME=/workspace/sport-android-user
export PATH=/workspace/sport-toolchain/java17/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
flock /tmp/experience2027-gradle.lock /workspace/sport-toolchain/gradle-9.6.0/bin/gradle :engine-core:test \
 --tests com.programmesport.chemin.c6.PathPlacementMethodCapsTest \
 --tests com.programmesport.chemin.c6.PathPlacementTest \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.AmbitionRevisionControllerTest \
 --tests com.programmesport.adaptive.AmbitionPlannedSessionSafetyTest \
 --tests com.programmesport.adaptive.AmbitionRevisionApplicationJourneyTest \
 -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
 --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 \
 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 \
 2>&1 | tee /tmp/ambition-c7-host-final-run1.log
