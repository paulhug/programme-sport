#!/usr/bin/env bash
set -euo pipefail
flock /tmp/experience2027-gradle.lock bash /tmp/body-ambition-preflight-and-gradle.sh \
 :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.BodyAmbitionBindingTest \
 --tests com.programmesport.adaptive.BodyAmbition2027Test \
 --tests com.programmesport.adaptive.BodyAmbitionHostJourneyTest \
 --tests com.programmesport.adaptive.DigitalBodyJourneyTest \
 --init-script /tmp/glm-progress-test-memory.init.gradle \
 -Dorg.gradle.jvmargs=-Xmx1536m > /tmp/body-ambition-app-only.log 2>&1
