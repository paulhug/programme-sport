set -o pipefail
O=/workspace/q106-8246-out
S=82461af4a587ba1b3bebe72b944c81dd36d7b124
R=https://github.com/paulhug/programme-sport
head106(){ git ls-remote $R refs/pull/106/head | cut -f1; }
# Sérialisation : attendre la fin des campagnes #107 en cours (Gradle CLI ou run.sh q107), max 120 min
for i in $(seq 1 720); do
  pgrep -f 'q107-47dc-out|q107-2f45-out|q106-b885-out/run.sh' >/dev/null || pgrep -f 'gradle-gradle-cli-main' >/dev/null || break
  sleep 10
done
date -Iseconds > $O/t-wait-end
cd /workspace/q106-8246; source /workspace/gb3/env.sh; export ANDROID_HOME=/home/box/android-sdk; export SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
[ "$(git rev-parse HEAD)" = $S ] || { echo "SHA inattendu" > $O/abort; exit 2; }
[ -z "$(git status --porcelain)" ] || { echo "arbre sale" > $O/abort; exit 2; }
H=$(head106); echo "$H" > $O/t-lsremote-before-compile; [ "$H" = $S ] || { echo "$H" > $O/SUPERSEDED; exit 3; }
java -version > $O/jdk17-version.txt 2>&1; $SPORT_TEST_JAVA_HOME/bin/java -version > $O/jdk21-version.txt 2>&1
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
H=$(head106); echo "$H" > $O/t-lsremote-before-tests; [ "$H" = $S ] || { echo "$H" > $O/SUPERSEDED; }
date -Iseconds > $O/t-tests-start
gradle --dependency-verification=strict --no-daemon --console=plain --continue \
 :engine-core:test --tests 'com.programmesport.SportPlannerHorizonPastSlotsTest' --tests 'com.programmesport.SportPlannerTest' --tests 'com.programmesport.SportPlannerDstTest' --tests 'com.programmesport.SportPlannerCivilTimePolicyTest' --tests 'com.programmesport.SportReceptionLoopTest' --tests 'com.programmesport.SportIntegrationReadinessTest' \
 :experience-2027:test --tests '*OutdoorPlanningTest' --tests '*OutdoorPlanningBindingTest' \
 :app-ui:testDebugUnitTest --tests '*PlanningDstBoundaryTest' --tests '*PlanningCivilCorrectionJourneyTest' --tests '*PlanningJourneyTest' --tests '*SportConvergenceJourneyTest' --tests '*OutdoorPlanning2027JourneyTest' \
 > $O/gradle-tests.log 2>&1
echo "EXIT $?" >> $O/gradle-tests.log; date -Iseconds > $O/t-tests-end
mkdir -p $O/xml; for m in engine-core experience-2027 app-ui; do d=/workspace/q106-8246/$m/build/test-results; [ -d $d ] && cp -r $d $O/xml/$m; done
H=$(head106); echo "$H" > $O/t-lsremote-after; [ "$H" = $S ] || echo "$H" > $O/SUPERSEDED
date -Iseconds > $O/t-done
