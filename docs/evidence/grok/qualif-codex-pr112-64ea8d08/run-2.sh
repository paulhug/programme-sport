#!/bin/bash
source /workspace/q112-out/lib.sh
while [ ! -f /workspace/q112-out/diag-24f471a6/DONE ] && [ ! -f /workspace/q112-out/diag-24f471a6/STOP ]; do sleep 15; [ -z "$(pgrep -f run-all.sh)" ] && break; done
# Correctifs de tests (branche diagnostique, enfant de 24f471a6)
W=/workspace/q112-64ea-tests O=/workspace/q112-out/diag-6932b26a SHA=6932b26a7d5ac4b1fb8892687e1447f30178b043
stage T1-correctifs-tests --continue :app-ui:testDebugUnitTest $(R OutdoorCivilDateJourneyTest ActivityFormIntegrityJourneyTest HealthBackfillV2PersistenceTest HealthBackfillHostTest HealthRecentReadStoreTest)
# Témoins de base pour les 3 échecs Experience
EX="--tests com.programmesport.experience.outdoor.OutdoorRouteTest --tests com.programmesport.experience.pedagogy.Family12Test --tests com.programmesport.experience.pedagogy.PedagogyTest"
W=/workspace/q112-base-9152 O=/workspace/q112-out/base-91521b3c SHA=$(git -C /workspace/q112-base-9152 rev-parse HEAD)
stage B1-experience --continue :experience-2027:test $EX
W=/workspace/q112-base-8eab O=/workspace/q112-out/base-8eab4968 SHA=8eab4968ee14b1dfc4b4ce64618a8166c06fe003
stage B1-experience --continue :experience-2027:test $EX
touch /workspace/q112-out/RUN2-DONE
