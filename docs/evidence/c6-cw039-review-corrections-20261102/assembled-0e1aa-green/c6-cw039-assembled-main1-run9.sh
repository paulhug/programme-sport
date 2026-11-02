#!/bin/bash
set -o pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/c6-cw039-assembled-main1-run9-steps.sh 2>&1 | tee /tmp/c6-cw039-assembled-main1-run9.log
