#!/bin/bash
source /workspace/q112-out/lib.sh
# A. SHA Codex exact : compilation
W=/workspace/q112-64ea O=/workspace/q112-out/codex-64ea8d08 SHA=64ea8d084c8b7e008070da59a50b505564996315
stage P1-compilation --continue $CT
# B. Branche diagnostique (ne qualifie pas le SHA Codex)
W=/workspace/q112-64ea-fix O=/workspace/q112-out/diag-24f471a6 SHA=24f471a683729f266200845ad124c74df8d835f1
stage P1-compilation --continue $CT
grep -q '^EXIT 0' $O/P1-compilation/gradle.log || { touch $O/STOP; exit 1; }
stage P2-jvm --continue :content:test :engine-core:test $(E FirstTrainingTest SportPlannerTest SportPlannerDstTest SportPlannerCivilTimePolicyTest SportPlannerHorizonPastSlotsTest ActivityCivilTimeTest OutdoorTimezoneTest ConvergedSettingsTest AssessmentBatteryTest ActivityFormCorrectionTest OutdoorJournalContractTest OutdoorRecordingJournalTest EnduranceProgressTest EngineTest) :experience-2027:test
stage P3-planning-tractions --continue :app-ui:testDebugUnitTest $(R PlanningDstBoundaryTest PlanningCivilCorrectionJourneyTest PlanningUndoReceiptJourneyTest PlanningJourneyTest PlanningSheetReachabilityTest PlanningSheetReachabilitySmallTest OutdoorPlanning2027JourneyTest FirstPullupFeedbackTest FirstPullupAssessmentUiTest FirstPullupProgramJourneyTest FirstPullupJournalTest SportLab46PersistenceTest Programs2027PlatformJourneyTest)
stage P4-sante-outdoor-communs --continue :app-ui:testDebugUnitTest $(R HealthBackfillHostTest HealthBackfillV2PersistenceTest HealthRecentReadStoreTest HealthPlatformStoreTest HealthSync2027JourneyTest HealthSyncIntegrationTest HealthPortableRoundTripTest HealthPortableRecoveryTest OutdoorCivilDateJourneyTest OutdoorRecordingRuntimeTest OutdoorTraceBackupTest OutdoorRestorePublicationTest EncryptedBackupIntegrationTest OutdoorJournalJourneyTest OutdoorGuidanceExperienceBindingTest SportConvergenceJourneyTest ActivityFormIntegrityJourneyTest ActivityTimestampJourneyTest SportNamesConvergenceTest ProgressRhythm2027JourneyTest)
stage P5-noms-herites --continue :app-ui:testDebugUnitTest $(R SessionChangeTest SessionChangeSheetTest SessionChangeCompactSheetTest SessionChangeGuardSheetTest SessionChangeGuardTest Multisport49HostTest OnDemandJournalStartTest SportLab46LoadUiTest UnknownLoadIntegrationTest CapacitiesJourneyTest HealthMappingTest OfflineMapJourneyTest PedagogyInventoryPlatformTest PedagogyResources2027Test PerformanceReviewJourneyTest UiJourneyTest)
for i in 1 2 3; do stage P6-tractions-rep$i :app-ui:testDebugUnitTest $(R FirstPullupProgramJourneyTest); done
stage P7-apk-test :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
touch $O/DONE
