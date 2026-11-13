#!/usr/bin/env bash
set -euo pipefail
export JAVA_HOME=/workspace/sport-toolchain/java21
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_USER_HOME=/workspace/sport-android-user
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
exec flock /tmp/experience2027-gradle.lock /workspace/sport-toolchain/gradle-9.6.0/bin/gradle --no-daemon -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 -PsamsungSdkAar=/workspace/sport-cache/samsung-health-data-1.1.0.aar -PrequireSamsungSdk=true "$@"
