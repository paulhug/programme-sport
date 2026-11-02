#!/usr/bin/env bash
set -euo pipefail
available_kib=$(df -Pk /workspace | awk 'NR==2 {print $4}')
if (( available_kib < 1572864 )); then
 echo "INFRA_INSUFFICIENT_SPACE_${available_kib}"
 exit 70
fi
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
exec bash /tmp/c10-maplibre-qualification-gradle.sh :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.NativeRenderWitnessTest :app-ui:compileDebugAndroidTestKotlin -PrequireSamsungSdk=true --continue
