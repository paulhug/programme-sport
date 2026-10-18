#!/usr/bin/env bash
# Qualification ciblée, sans assemble/install/signature et sans modification des dépendances.
set -euo pipefail
expected_sha=${1:?Fournir le SHA exact à qualifier}
[[ "$expected_sha" =~ ^[0-9a-f]{40}$ ]] || { echo 'SHA complet requis' >&2; exit 2; }
actual_sha=$(git rev-parse HEAD)
[[ "$actual_sha" == "$expected_sha" ]] || { echo 'Le checkout ne correspond pas au SHA demandé' >&2; exit 2; }
git diff --quiet && git diff --cached --quiet || { echo 'Checkout modifié : qualification refusée' >&2; exit 2; }
report_dir="build/reports/codex-pr99/$actual_sha"
mkdir -p "$report_dir"
printf '%s\n' "$actual_sha" > "$report_dir/source-sha.txt"
java -version > "$report_dir/java-version.txt" 2>&1
common=(--dependency-verification=strict --no-daemon --no-build-cache --max-workers=2 --console=plain)
run_phase() {
    local phase=$1
    shift
    printf 'QUALIFICATION_PR99 %s BEGIN %s\n' "$phase" "$actual_sha"
    ./gradlew "$@" "${common[@]}" 2>&1 | tee "$report_dir/$phase.log"
    printf 'QUALIFICATION_PR99 %s END %s\n' "$phase" "$actual_sha"
}
python3 tools/check_lcl24_admission.py | tee "$report_dir/admission.txt"
python3 tools/check_illustration_coverage.py | tee "$report_dir/coverage.txt"
python3 -m unittest discover -s tools -p test_illustration_coverage.py 2>&1 | tee "$report_dir/python.txt"
run_phase c1 :engine-core:test \
    --tests com.programmesport.ActiveDurationTest --tests com.programmesport.ActiveConsumersTest \
    --tests com.programmesport.ActiveDurationIntegrationTest --tests com.programmesport.RouteNetworkRankTest \
    --tests com.programmesport.RouteVariantSearchTest --tests com.programmesport.OutdoorJournalContractTest \
    --tests com.programmesport.OutdoorRecordingJournalTest
run_phase c2 :exercise-visual-2027:test \
    --tests com.programmesport.visual.IllustrationRegister2027Test \
    --tests com.programmesport.visual.IllustrationCoverage2027Test \
    --tests com.programmesport.visual.AuthoredRenderLock2027Test
run_phase c3 :connectors:testDebugUnitTest --tests com.programmesport.RouteVariantTransportTest
run_phase c4 :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin
run_phase c5 :app-ui:testDebugUnitTest \
    --tests com.programmesport.adaptive.ActiveDurationUiTest \
    --tests com.programmesport.adaptive.ExerciseIllustration2027JourneyTest \
    --tests com.programmesport.adaptive.OutdoorJournalJourneyTest \
    --tests com.programmesport.adaptive.RouteItineraryJourneyTest \
    --tests com.programmesport.adaptive.OutdoorRecordingCommandGuardTest \
    --tests com.programmesport.adaptive.OutdoorRestorePublicationTest \
    --tests com.programmesport.adaptive.OutdoorRecordingJourneyTest \
    --tests com.programmesport.adaptive.OutdoorRecordingRuntimeTest \
    --tests com.programmesport.adaptive.OutdoorRecordingServiceTest \
    --tests com.programmesport.adaptive.OutdoorTraceBackupTest
printf 'QUALIFICATION_PR99 COMPLETE %s — journaux : %s\n' "$actual_sha" "$report_dir"
