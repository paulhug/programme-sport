set -o pipefail
O=/workspace/q106-85ac-out
# Attendre la fin de la campagne 43e45046 (tests) pour éviter la concurrence mémoire
for i in $(seq 1 180); do [ -f /workspace/q106-43e4-out/t-tests-end ] && break; pgrep -f 'q106-43e4' >/dev/null || break; sleep 10; done
date -Iseconds > $O/t-wait-end
cd /workspace/q106-85ac; source /workspace/gb3/env.sh; export ANDROID_HOME=/home/box/android-sdk
[ "$(git rev-parse HEAD)" = 85aca20f84d917221dfbafc35589f7f8121cee1f ] || { echo "SHA inattendu" > $O/abort; exit 2; }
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
 :engine-core:test --tests 'com.programmesport.SportPlannerTest' --tests 'com.programmesport.SportPlannerDstTest' --tests 'com.programmesport.SportPlannerCivilTimePolicyTest' --tests 'com.programmesport.SportReceptionLoopTest' --tests 'com.programmesport.SportIntegrationReadinessTest' \
 :app-ui:testDebugUnitTest --tests '*PlanningDstBoundaryTest' --tests '*PlanningCivilCorrectionJourneyTest' --tests '*SportConvergenceJourneyTest' \
 > $O/gradle-tests.log 2>&1
echo "EXIT $?" >> $O/gradle-tests.log; date -Iseconds > $O/t-tests-end
