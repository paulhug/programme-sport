cd /workspace/q106-8246-diag; source /workspace/gb3/env.sh; export ANDROID_HOME=/home/box/android-sdk SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
gradle --dependency-verification=strict --no-daemon --console=plain :app-ui:testDebugUnitTest --tests '*PlanningCivilCorrectionJourneyTest' --tests '*PlanningDstBoundaryTest' --tests '*PlanningJourneyTest' --tests '*OutdoorPlanning2027JourneyTest' > /workspace/q106-8246-diag-out/gradle-diag2.log 2>&1
echo "EXIT $?" >> /workspace/q106-8246-diag-out/gradle-diag2.log; date -Iseconds > /workspace/q106-8246-diag-out/t-done2
