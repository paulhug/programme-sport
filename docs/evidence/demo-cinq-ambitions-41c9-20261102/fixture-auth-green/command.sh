#!/usr/bin/env bash
set -euo pipefail
cd /workspace/progress307-c3-correction
[[ $(git rev-parse HEAD) == 41c9ee83f9bbb23df1a5c75467c333c2a404b829 ]]
[[ $(df --output=avail -B1 /workspace | tail -1) -ge 1610612736 ]]
[[ -s /workspace/sport-android-user/debug.keystore ]]
printf '%s  %s\n' f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654 /workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar | sha256sum -c -
export JAVA_HOME=/workspace/sport-toolchain/java21
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_USER_HOME=/workspace/sport-android-user
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
export PATH="$JAVA_HOME/bin:$PATH"
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.FiveAmbitionsApplicationJourneyTest.canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres --offline --dependency-verification=strict --no-daemon --max-workers=1 -PrequireSamsungSdk=true -Porg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 -Dorg.gradle.jvmargs=-Xmx1536m --console=plain --init-script /tmp/candidate-beta1-test-home.init.gradle
