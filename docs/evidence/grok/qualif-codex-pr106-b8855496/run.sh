set -o pipefail
O=/workspace/q106-b885-out
S=b8855496fb32f990a96d20981aea28d1422291c3
# Attendre la fin des campagnes 85aca20f et 43e45046 en cours (mémoire 15 Go partagée)
for i in $(seq 1 360); do
  pgrep -f 'q106-85ac|q106-43e4' >/dev/null || break
  sleep 10
done
date -Iseconds > $O/t-wait-end
cd /workspace/q106-b885; source /workspace/gb3/env.sh; export ANDROID_HOME=/home/box/android-sdk
[ "$(git rev-parse HEAD)" = $S ] || { echo "SHA inattendu" > $O/abort; exit 2; }
[ -z "$(git status --porcelain)" ] || { echo "arbre sale" > $O/abort; exit 2; }
git ls-remote https://github.com/paulhug/programme-sport refs/pull/106/head > $O/t-lsremote2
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
 :engine-core:test --tests 'com.programmesport.SportPlannerHorizonPastSlotsTest' --tests 'com.programmesport.SportPlannerTest' --tests 'com.programmesport.SportPlannerDstTest' --tests 'com.programmesport.SportPlannerCivilTimePolicyTest' --tests 'com.programmesport.SportReceptionLoopTest' --tests 'com.programmesport.SportIntegrationReadinessTest' \
 :experience-2027:test --tests '*OutdoorPlanningTest' --tests '*OutdoorPlanningBindingTest' \
 :app-ui:testDebugUnitTest --tests '*PlanningDstBoundaryTest' --tests '*PlanningCivilCorrectionJourneyTest' --tests '*PlanningJourneyTest' --tests '*SportConvergenceJourneyTest' --tests '*OutdoorPlanning2027JourneyTest' \
 > $O/gradle-tests.log 2>&1
echo "EXIT $?" >> $O/gradle-tests.log; date -Iseconds > $O/t-tests-end
