#!/usr/bin/env bash
set -euo pipefail
cd /workspace/progress307-c3-correction
export JAVA_HOME=/workspace/sport-toolchain/java21
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_USER_HOME=/workspace/sport-android-user
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export PATH="$JAVA_HOME/bin:$PATH"
exec /workspace/sport-toolchain/gradle-9.6.0/bin/gradle :experience-2027:test --tests com.programmesport.experience.progress.AmbitionCapacityFactsTest --tests com.programmesport.experience.progress.AmbitionCapacityFactsReceptionCounterTest --tests com.programmesport.experience.progress.AmbitionCapacityProvenanceReceptionCounterTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.ProgressAmbitionCapacitiesJourneyTest --init-script /tmp/candidate-beta1-test-home.init.gradle --offline --dependency-verification=strict --no-daemon --max-workers=1 -PrequireSamsungSdk=true -Porg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 -Dorg.gradle.jvmargs=-Xmx1536m --console=plain
