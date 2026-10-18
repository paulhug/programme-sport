set -o pipefail
O=/workspace/q107-8eab-out
SHA=8eab4968ee14b1dfc4b4ce64618a8166c06fe003
# Attente de ressources : RAM disponible >= 5 Gio et au plus 1 autre build Gradle client actif (max 45 min)
for i in $(seq 1 270); do
  av=$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)
  n=$(pgrep -fc 'gradle-cli-main|gradle-wrapper.jar' || true)
  [ "$av" -ge 5 ] && [ "$n" -le 1 ] && break; sleep 10; done
echo "attente fin $(date -Iseconds) avail=${av}G clients=${n}" > $O/t-wait-end
export JAVA_HOME=/home/box/tools/jdk21 PATH=/home/box/tools/jdk21/bin:/home/box/tools/gradle-9.6.0/bin:$PATH ANDROID_HOME=/home/box/android-sdk
cd /workspace/q107-8eab
[ "$(git rev-parse HEAD)" = $SHA ] && [ -z "$(git status --porcelain)" ] || { echo "SHA ou arbre inattendu" > $O/abort; exit 2; }
git ls-remote https://github.com/paulhug/programme-sport refs/pull/107/head > $O/t-lsremote-before
java -version > $O/jdk-version.txt 2>&1
date -Iseconds > $O/t-compile-start
gradle --dependency-verification=strict --no-daemon --console=plain \
 :domain-model:compileKotlin :domain-model:compileTestKotlin \
 :engine-core:compileKotlin :engine-core:compileTestKotlin \
 :experience-2027:compileKotlin :experience-2027:compileTestKotlin :exercise-visual-2027:compileTestKotlin \
 :data-local:compileDebugKotlin :data-local:compileDebugUnitTestKotlin :data-local:compileDebugAndroidTestKotlin \
 :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin \
 > $O/gradle-compile.log 2>&1
echo "EXIT $?" >> $O/gradle-compile.log; date -Iseconds > $O/t-compile-end
grep -q '^EXIT 0' $O/gradle-compile.log || exit 1
gradle --dependency-verification=strict --no-daemon --console=plain --continue \
 :engine-core:test --tests 'com.programmesport.FirstTrainingTest' --tests 'com.programmesport.SportPlannerTest' --tests 'com.programmesport.SportPlannerDstTest' --tests 'com.programmesport.SportPlannerCivilTimePolicyTest' --tests 'com.programmesport.SportPlannerHorizonPastSlotsTest' \
 :app-ui:testDebugUnitTest --tests 'com.programmesport.adaptive.FirstPullupFeedbackTest' --tests 'com.programmesport.adaptive.FirstPullupAssessmentUiTest' --tests 'com.programmesport.adaptive.FirstPullupProgramJourneyTest' --tests 'com.programmesport.adaptive.FirstPullupJournalTest' --tests 'com.programmesport.adaptive.SportLab46PersistenceTest' --tests 'com.programmesport.adaptive.Programs2027PlatformJourneyTest' --tests 'com.programmesport.adaptive.PlanningDstBoundaryTest' --tests 'com.programmesport.adaptive.PlanningCivilCorrectionJourneyTest' --tests 'com.programmesport.adaptive.SportConvergenceJourneyTest' \
 > $O/gradle-tests.log 2>&1
echo "EXIT $?" >> $O/gradle-tests.log; date -Iseconds > $O/t-tests-end
mkdir -p $O/xml && cp engine-core/build/test-results/test/*.xml app-ui/build/test-results/testDebugUnitTest/*.xml $O/xml/ 2>/dev/null
git ls-remote https://github.com/paulhug/programme-sport refs/pull/107/head > $O/t-lsremote-after
