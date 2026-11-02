#!/usr/bin/env bash
set -euo pipefail
body_free_bytes=$(df -PB1 /workspace | awk 'NR==2 {print $4}')
if (( body_free_bytes < 1610612736 )); then
  echo "INFRA: below 1.5 GiB free before Body compilation ($body_free_bytes bytes); no Gradle started."
  exit 75
fi
exec bash /tmp/body-ambition-gradle.sh "$@"
