#!/usr/bin/env bash
set -euo pipefail
cd /workspace/progress307-c3-correction
expected=41c9ee83f9bbb23df1a5c75467c333c2a404b829
[[ $(git rev-parse HEAD) == "$expected" ]]
[[ -z $(git status --porcelain) ]]
[[ -f /workspace/sport-android-user/debug.keystore ]]
[[ $(stat -c %s /workspace/sport-android-user/debug.keystore) -gt 0 ]]
printf '%s  %s\n' f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654 /workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar | sha256sum -c -
printf '%s  %s\n' 11c70cdaa3c973fe708c465783c6a8718552a2d17835693372ab765985a36488 app-ui/src/test/resources/chemin/base-fr-before-d37.json | sha256sum -c -
[[ $(df --output=avail -B1 /workspace | tail -1) -gt 1610612736 ]]
df -h /workspace /tmp
export JAVA_HOME=/workspace/sport-toolchain/java21
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_USER_HOME=/workspace/sport-android-user
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
export PATH="$JAVA_HOME/bin:$PATH"
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.AmbitionDeclarationCreationApplicationJourneyTest.theFirstDeclarationIsCreatedEditedDeletedUndoneThenExplicitlyChosenAndAdoptedWithoutAProfileGoal \
 --tests com.programmesport.adaptive.AmbitionDeclarationCreationApplicationJourneyTest.aPackUpgradeRefusesOldChoicesUntilSourceAndGoalAreExplicitlyReviewedAgain \
 :app-ui:assembleDebug \
 --offline --dependency-verification=strict --no-daemon --max-workers=1 \
 -PrequireSamsungSdk=true \
 -Porg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 \
 -Dorg.gradle.jvmargs=-Xmx1536m --console=plain \
 --init-script /tmp/candidate-beta1-test-home.init.gradle
