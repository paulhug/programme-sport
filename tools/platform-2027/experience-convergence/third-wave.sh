#!/usr/bin/env bash
# Convergence n°3 only. Native instrumentation uses tools/native-durability separately.
set -euo pipefail
cd "$(dirname "$0")/../../.."
: "${SAMSUNG_SDK_AAR:?Supply the official Samsung 1.1.0 AAR}"
./gradlew --no-daemon --console=plain :app-ui:compileDebugKotlin
./gradlew --no-daemon --console=plain \
 :experience-2027:test --tests com.programmesport.experience.pedagogy.PedagogyTest \
 --tests com.programmesport.experience.outdoor.OutdoorRouteTest \
 --tests com.programmesport.experience.outdoor.OutdoorOutingTest \
 --tests com.programmesport.experience.training.TrainingEngineTest \
 :exercise-visual-2027:test --tests com.programmesport.visual.explorer.ExerciseExplorerTest \
 --tests com.programmesport.visual.guide.ExerciseGuideTest --tests com.programmesport.visual.ExerciseVisualsTest \
 :exercise-media-v2:test --tests com.programmesport.media.InstructionAndFigureTest \
 :anatomy-v2:test --tests com.programmesport.anatomy.ExerciseAnatomyTest --tests com.programmesport.anatomy.AnatomyAtlas2027Test \
 :editorial-2027:test --tests com.programmesport.editorial.EditorialTest \
 :engine-core:test --tests com.programmesport.LiveSuggestionsTest.tempoAcceptsExistingConventionsAndRejectsIncompleteOrInvalidNumericPhases \
 --tests com.programmesport.RouteWaypointEditsTest --tests com.programmesport.OutdoorProgressTest --tests com.programmesport.RouteTerrainTest \
 :connectors:testDebugUnitTest --tests com.programmesport.RouteControllerTest --tests com.programmesport.RouteOrderedServiceTest
suites=(
 PedagogyResources2027Test ExerciseSheet2027JourneyTest ExerciseExplorer2027Test
 ExplorerConvergencePlatformTest ExplorerNativeTypographyConvergenceTest PedagogyInventoryPlatformTest
 TempoConvergence2027Test OutdoorRoute2027JourneyTest OutdoorOutingHost2027Test OutdoorOfflineCoverage2027Test
 ExperienceConvergencePerformanceTest MapNativeLifetimeTest NativeMapGestureHostTest
 OutdoorMapLocationTest OutdoorLocationControllerTest OutdoorLocationUiTest OutdoorPlatformBoundaryTest
 RouteItineraryJourneyTest RouteWaypointsDragTest RouteProfileInspectionTest OfflineMapJourneyTest
 SecurityAudit027IntegrationTest ExperienceConvergenceJourneyTest EditorialPersistenceTest
 Run52ProductShellTest Progress2027JourneyTest AssistantPurgeRaceTest
)
args=()
for suite in "${suites[@]}"; do args+=(--tests "com.programmesport.adaptive.$suite"); done
for method in attachDetachAndNewOwnerKeepDurableSessionAndClock repositoryRecreatedDuringWriteReplaysReceiptRatherThanResult; do
 args+=(--tests "com.programmesport.adaptive.ActiveSessionRuntimeTest.$method")
done
./gradlew --no-daemon --console=plain -I tools/platform-2027/experience-convergence/third-wave.init.gradle \
 :app-ui:testDebugUnitTest "${args[@]}"
