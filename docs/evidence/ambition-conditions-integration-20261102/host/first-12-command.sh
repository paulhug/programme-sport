#!/bin/bash
set -o pipefail
cd /workspace/ambition-conditions-integration || exit 1
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_USER_HOME=/workspace/sport-android-user
export PATH=/workspace/sport-toolchain/java17/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.AmbitionProtocolApplicationJourneyTest \
 --tests com.programmesport.adaptive.AmbitionConfiguredPageBindingTest \
 --tests com.programmesport.adaptive.AmbitionAtelierControllerTest \
 --tests com.programmesport.adaptive.AmbitionDraftStoreTest \
 -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
 --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 \
 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 \
 2>&1 | tee /tmp/ambition-conditions-host-gradle.log
