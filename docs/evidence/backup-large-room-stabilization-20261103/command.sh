#!/usr/bin/env bash
set -uo pipefail
cd /workspace/body-ambition-demands
[[ $(git branch --show-current) == codex/backup-large-replay-stabilization-20261103 ]] || exit 76
[[ $(git rev-parse HEAD) == 2459bb086a38e4aa4dc31b3289aae2b6297eb750 ]] || exit 76
[[ -z $(git diff --name-only) ]] || exit 76
if [[ $(df --output=avail -B1 /workspace | tail -1) -lt 1610612736 ]]; then echo "INFRA: less than1.5GiB; no JVM.";exit 75;fi
printf '%s  %s\n' f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654 /workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar | sha256sum -c -
export JAVA_HOME=/workspace/sport-toolchain/java21
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_USER_HOME=/workspace/sport-android-user
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
export PATH="$JAVA_HOME/bin:$PATH"
evidence=/tmp/backup-large-replay-run1
mkdir -p "$evidence"
git rev-parse HEAD > "$evidence/source-sha.txt"
df -B1 /workspace > "$evidence/disk-before.txt"
xml=app-ui/build/test-results/testDebugUnitTest/TEST-com.programmesport.adaptive.LargeSportBackupRestoreTest.xml
if [[ -f "$xml" ]]; then cp "$xml" "$evidence/previous-result.xml"; rm "$xml";fi
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.LargeSportBackupRestoreTest.authenticated416EventArchiveOver50MiBReopensWithExactHistoryAndHeldPath --offline --dependency-verification=strict --no-daemon --max-workers=1 -PrequireSamsungSdk=true -Porg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 -Dorg.gradle.jvmargs=-Xmx1536m --console=plain --init-script /tmp/backup-large-1536.init.gradle
status=$?
cp "$xml" "$evidence/" 2>/dev/null || true
printf '%s\n' "$status" > "$evidence/exit-status.txt"
exit "$status"
