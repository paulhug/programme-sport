#!/usr/bin/env bash
set -euo pipefail
journey_free_kib=$(df -Pk /workspace | awk 'NR==2 {print $4}')
if (( journey_free_kib < 1572864 )); then
    echo "INFRA_INSUFFICIENT_SPACE_BEFORE_GRADLE: ${journey_free_kib}KiB available; 1572864KiB required"
    exit 70
fi
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
exec bash /tmp/held-path-twelve-week-gradle.sh :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.HeldPathTwelveWeekJourneyTest -PrequireSamsungSdk=true
