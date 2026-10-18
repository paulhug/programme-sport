set -o pipefail
O=/workspace/q107-47dc-out/diag
export JAVA_HOME=/home/box/tools/jdk21 PATH=/home/box/tools/jdk21/bin:/home/box/tools/gradle-9.6.0/bin:$PATH ANDROID_HOME=/home/box/android-sdk
cd /workspace/q107-47dc-diag
[ "$(git rev-parse --short=8 HEAD)" = b109c5c8 ] || exit 2
gradle --dependency-verification=strict --no-daemon --console=plain --continue \
 :engine-core:test --tests 'com.programmesport.FirstTrainingTest' --tests 'com.programmesport.SportPlannerTest' --tests 'com.programmesport.SportPlannerDstTest' --tests 'com.programmesport.SportPlannerCivilTimePolicyTest' --tests 'com.programmesport.SportPlannerHorizonPastSlotsTest' \
 :app-ui:testDebugUnitTest --tests 'com.programmesport.adaptive.FirstPullupFeedbackTest' --tests 'com.programmesport.adaptive.FirstPullupAssessmentUiTest' --tests 'com.programmesport.adaptive.FirstPullupProgramJourneyTest' --tests 'com.programmesport.adaptive.FirstPullupJournalTest' --tests 'com.programmesport.adaptive.SportLab46PersistenceTest' --tests 'com.programmesport.adaptive.Programs2027PlatformJourneyTest' --tests 'com.programmesport.adaptive.PlanningDstBoundaryTest' --tests 'com.programmesport.adaptive.PlanningCivilCorrectionJourneyTest' --tests 'com.programmesport.adaptive.SportConvergenceJourneyTest' \
 > $O/gradle-tests.log 2>&1
echo "EXIT $?" >> $O/gradle-tests.log; date -Iseconds > $O/t-tests-end
mkdir -p $O/xml && cp engine-core/build/test-results/test/*.xml app-ui/build/test-results/testDebugUnitTest/*.xml $O/xml/ 2>/dev/null
