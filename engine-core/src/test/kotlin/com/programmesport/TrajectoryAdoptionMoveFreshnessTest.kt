package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class TrajectoryAdoptionMoveFreshnessTest {
    @Test fun changingOnlyTheTargetOfAMoveInvalidatesTheAdoptionCard() {
        val now=Instant.parse("2026-11-02T08:00:00Z").toEpochMilli()
        val exception=EngagementException("move",now,EngagementException.Kind.MOVED,movedDay=now+86400000,movedStartMinute=1080)
        val engagement=SportEngagement("club","Club synthétique","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=1,startMinute=1080,minutes=60,zoneId="Europe/Paris",exceptions=listOf(exception))
        val facts=UserTrajectoryFacts(Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings(timeZoneId="Europe/Paris")),engagements=listOf(engagement))
        val request=SimulationRequest(facts,listOf(UnchangedHypothesis()),now,14)
        val report=TrajectorySimulator.simulate(ContentPack.load(),request)
        val card=TrajectoryAdoption.card(request,report,"inchangee")
        for(changed in listOf(exception.copy(movedDay=now+2*86400000),exception.copy(movedStartMinute=1140))) {
            val fresh=facts.copy(engagements=listOf(engagement.copy(exceptions=listOf(changed))))
            val verification=TrajectoryAdoption.verify(card,fresh,now,14)
            assertFalse("A moved date/hour is a changed fact",verification.matches)
            assertTrue(FactSource.ENGAGEMENTS in verification.relevantChanges)
        }
        assertEquals(exception,facts.engagements.single().exceptions.single())
    }
}
