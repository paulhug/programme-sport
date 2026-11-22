#!/usr/bin/env bash
set -euo pipefail
cd /workspace/chemin-c4-c
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_USER_HOME=/workspace/sport-android-user
export PATH="$JAVA_HOME/bin:$PATH"
python3 -c 'import shutil; assert shutil.disk_usage("/workspace").free >= 1610612736, "D20_BUILD_DISK_BUDGET_BELOW_1_5_GIB"'
exec /workspace/sport-toolchain/gradle-9.6.0/bin/gradle "$@" --init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21
