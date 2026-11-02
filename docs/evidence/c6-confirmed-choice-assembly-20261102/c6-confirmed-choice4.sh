#!/bin/bash
set -o pipefail
cd /workspace/c6-confirmed-choice-assembly || exit 1
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_USER_HOME=/workspace/sport-android-user
export PATH=/workspace/sport-toolchain/java17/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
flock /tmp/experience2027-gradle.lock bash /tmp/c6-confirmed-choice-steps.sh
