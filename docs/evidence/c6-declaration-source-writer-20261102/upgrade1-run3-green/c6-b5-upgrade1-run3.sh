#!/bin/bash
set -o pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/c6-b5-upgrade1-run3-steps.sh 2>&1 | tee /tmp/c6-b5-upgrade1-run3.log
