#!/bin/bash
set -o pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/c6-b5-source-signal1-run4-steps.sh 2>&1 | tee /tmp/c6-b5-source-signal1-run4.log
