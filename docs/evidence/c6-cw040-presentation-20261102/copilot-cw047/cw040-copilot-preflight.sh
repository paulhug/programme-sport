#!/usr/bin/env bash
set -euo pipefail
cw040_free_bytes=$(df -PB1 /workspace | awk 'NR==2 {print $4}')
if (( cw040_free_bytes < 1610612736 )); then
 echo "INFRA: below 1.5 GiB free before CW040 correction compilation; Gradle not started."
 exit 75
fi
exec bash /tmp/cw040-gradle.sh "$@"
