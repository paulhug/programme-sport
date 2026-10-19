#!/bin/bash
source /workspace/q112-out/lib.sh
W=/workspace/q112-5746 O=/workspace/q112-out/codex-57461b2c SHA=57461b2c2de6181fe8929615a37bb8034aafee0d
mkdir -p $O
stage P1-compilation --continue $CT
if grep -q '^EXIT 0' $O/P1-compilation/gradle.log; then
stage P2-jvm --continue :content:test :engine-core:test $(E FirstTrainingTest SportPlannerTest SportPlannerDstTest SportPlannerCivilTimePolicyTest SportPlannerHorizonPastSlotsTest ActivityCivilTimeTest OutdoorTimezoneTest ConvergedSettingsTest AssessmentBatteryTest ActivityFormCorrectionTest OutdoorJournalContractTest OutdoorRecordingJournalTest EnduranceProgressTest EngineTest CwEngines002BodyweightOnlyWarmupTest CwEngines002ContractsTest CwEngines002GoldenTest CwEngines002HybridPainSafetyTest CwEngines002RareCodesTest CwEngines002TypedTest CwEngines002VmaUnitsDefectTest FreeRunGoalProgressTest) :experience-2027:test
stage P3-planning-tractions --continue :app-ui:testDebugUnitTest $(R PlanningDstBoundaryTest PlanningCivilCorrectionJourneyTest PlanningUndoReceiptJourneyTest PlanningJourneyTest PlanningSheetReachabilityTest PlanningSheetReachabilitySmallTest OutdoorPlanning2027JourneyTest FirstPullupFeedbackTest FirstPullupAssessmentUiTest FirstPullupProgramJourneyTest FirstPullupJournalTest SportLab46PersistenceTest Programs2027PlatformJourneyTest)
stage P4-sante-outdoor-communs --continue :app-ui:testDebugUnitTest $(R HealthBackfillHostTest HealthBackfillV2PersistenceTest HealthRecentReadStoreTest HealthPlatformStoreTest HealthSync2027JourneyTest HealthSyncIntegrationTest HealthPortableRoundTripTest HealthPortableRecoveryTest OutdoorCivilDateJourneyTest OutdoorRecordingRuntimeTest OutdoorTraceBackupTest OutdoorRestorePublicationTest EncryptedBackupIntegrationTest OutdoorJournalJourneyTest OutdoorGuidanceExperienceBindingTest SportConvergenceJourneyTest ActivityFormIntegrityJourneyTest ActivityTimestampJourneyTest SportNamesConvergenceTest ProgressRhythm2027JourneyTest)
stage P5-noms-herites-sport --continue :app-ui:testDebugUnitTest $(R SessionChangeTest SessionChangeSheetTest SessionChangeCompactSheetTest SessionChangeGuardSheetTest SessionChangeGuardTest Multisport49HostTest OnDemandJournalStartTest Training2027JourneyTest SportLab46LoadUiTest UnknownLoadIntegrationTest CapacitiesJourneyTest HealthMappingTest OfflineMapJourneyTest PedagogyInventoryPlatformTest PedagogyResources2027Test PerformanceReviewJourneyTest UiJourneyTest)
for i in 1 2 3; do stage P6-tractions-rep$i :app-ui:testDebugUnitTest $(R FirstPullupProgramJourneyTest); done
stage P7-apk-test :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
fi
# Instrumenté (TCG -accel off, jamais KVM), jusqu'à 2 essais d'émulateur
if grep -q '^EXIT 0' $O/P7-apk-test/gradle.log 2>/dev/null; then
 for essai in 1 2; do
  I=$O/instr-essai$essai; mkdir -p $I; cd $W
  GROK_EMU_LOG=$I/emulator.log sh tools/grok-instrumented/avd.sh grok-ps34 5580 > $I/avd.out 2>&1
  EPID=$(grep -o 'pid [0-9]*' $I/avd.out | cut -d' ' -f2); echo $EPID > $I/emulator.pid
  ok=0; for i in $(seq 1 80); do [ "$(timeout 20 adb -s emulator-5580 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { ok=1; break; }; kill -0 $EPID 2>/dev/null || break; sleep 15; done
  date -Iseconds > $I/boot-$ok
  if [ $ok = 1 ]; then
   timeout 3600 python3 /workspace/q99/natif_run.py $W emulator-5580 $I/natif "com.programmesport.NativeSportJournalTest,com.programmesport.NativeHealthDurabilityTest" > $I/natif.out 2>&1; echo "EXIT $?" >> $I/natif.out
   kill -0 $EPID 2>/dev/null && { timeout 5400 python3 tools/grok-instrumented/run.py --serial emulator-5580 --output $I/bench > $I/bench.out 2>&1; echo "EXIT $?" >> $I/bench.out; }
  fi
  alive=0; kill -0 $EPID 2>/dev/null && alive=1
  kill $EPID 2>/dev/null; sleep 10
  [ $alive = 1 ] && [ -f $I/natif/results.json ] && break
 done
fi
# Publication
P=/workspace/q112-pub2; D=docs/evidence/grok/qualif-codex-pr112-57461b2c; mkdir -p $P/$D
cp -r $O/* $P/$D/; find $P/$D -name done -delete; cp /workspace/q112-out/{lib.sh,run-5746.sh,sum.py} $P/$D/
cd $P/$D && { for d in P*; do [ -d $d/xml ] && python3 sum.py $d; done; for f in $(find . -name results.json); do python3 - $f <<'PY'
import json,sys
r=json.load(open(sys.argv[1])); cs=r.get('cases') or [dict(c,phase=p.get('phase')) for p in r.get('results',[]) for c in p.get('cases',[])]
ok=sum(1 for c in cs if c.get('status')=='PASSED'); print('###',sys.argv[1],'git_head',r.get('git_head'),f'{ok}/{len(cs)}','complet' if r.get('complete',True) else 'INCOMPLET')
for c in cs:
    if c.get('status')!='PASSED': print('  ✗',c.get('phase',''),c.get('class'),c.get('test'),c.get('status'))
PY
done; } > RESUME.txt 2>&1
cd $P && export GIT_AUTHOR_NAME="Grok Bot" GIT_AUTHOR_EMAIL=grok-bot@users.noreply.github.com GIT_COMMITTER_NAME="Grok Bot" GIT_COMMITTER_EMAIL=grok-bot@users.noreply.github.com
git add $D && git commit -qm "Qualification #112 au SHA exact 57461b2c : compilation, JVM, Robolectric et instrumenté (résultats bruts, RESUME.txt)" && git push -q -u origin grok/qualif-codex-pr112-57461b2c > /workspace/q112-out/push-5746.log 2>&1
rm -f /workspace/QUALIF-LOCK
touch /workspace/q112-out/DONE-5746
