#!/usr/bin/env bash
# Targeted convergence proof. No APK, packaging, signing, release or history gate.
set -euo pipefail
cd "$(dirname "$0")/../../.."
test_java="${SPORT_TEST_JAVA_HOME:-${JAVA_HOME:-}}"
if [[ -n "$test_java" ]]; then test_java="$test_java/bin/java"; else test_java="$(command -v java)"; fi
java_major=$("$test_java" -version 2>&1 | sed -n 's/.*version "\([0-9][0-9]*\).*/\1/p' | head -n 1)
if [[ -z "$java_major" || "$java_major" -lt 21 ]]; then
  echo "Robolectric API 36 requires Java 21 or later; provide SPORT_TEST_JAVA_HOME." >&2
  exit 1
fi
: "${SAMSUNG_SDK_AAR:?Supply the owner-provided official Samsung 1.1.0 AAR}"
./gradlew --no-daemon --console=plain :app-ui:compileDebugKotlin
./gradlew --no-daemon --console=plain :experience-2027:test :exercise-visual-2027:test :editorial-2027:test
./gradlew --no-daemon --console=plain :engine-core:test --tests com.programmesport.AssistantModelPrivacyTest --tests com.programmesport.AssistantConversationPromptTest --tests com.programmesport.AssistantTurnRunnerTest
suites=(
 Health2027JourneyTest PrivacySurfaceLifecycleTest HealthMetricV2JourneyTest
 HealthMetricAggregationJourneyTest HealthConvergenceReadingTest HealthSourceDatesRegressionTest
 HealthCorrectionJourneyTest HealthPointCorrectionJourneyTest HealthCorrectionStoreTest HealthMultiSourceJourneyTest
 ExerciseExplorer2027Test ExplorerConvergencePlatformTest ExplorerNativeTypographyConvergenceTest ProductChartGapsTest
 Run52ProductShellTest ExperienceConvergenceJourneyTest TodayHealthSignalsTest
 SamsungNavigationJourneyTest HealthSessionJourneyTest
 EditorialPersistenceTest EditorialInterimMigrationTest EditorialExportRelayTest
 AssistantContextRestoreTest AssistantLifecyclePlatformTest AssistantSessionTest AssistantPurgeRaceTest
)
args=()
for suite in "${suites[@]}"; do args+=(--tests "com.programmesport.adaptive.$suite"); done
for scenario in emptyJournalDoesNotInventPerformanceAndNavigationWorks fullSessionPreviewThenStartShowsAnExplicitActualForm exerciseDetailReturnsToTheLiveDraftWithoutValidatingIt exerciseDetailsReturnToThePreviewAndTheExerciseNameIsNotALink lexiconSearchIgnoresAccentsAndReturnsFromTheLinkedExercise; do
  args+=(--tests "com.programmesport.adaptive.UiJourneyTest.$scenario")
done
for scenario in AllEightRunningTestsAreReachableFromHomeWithoutAnExerciseSearch BodyShortcutSelectsTheBackWithoutInventingAPainRecord CourseSearchInBuilderNeverPresentsASquatAsTheResult WeightSearchConvertsAnExplicitPairListToBoundsAndSurvivesBackupRestore; do
  args+=(--tests "com.programmesport.adaptive.FeatureDiscoveryJourneyTest.$scenario*")
done
args+=(--tests "com.programmesport.adaptive.SamsungUpgradeJourneyTest.migration17AndImportRemainAvailableAfterActivityRecreation")
./gradlew --no-daemon --console=plain -I tools/platform-2027/experience-convergence/jvm-isolation.init.gradle :app-ui:testDebugUnitTest "${args[@]}"
