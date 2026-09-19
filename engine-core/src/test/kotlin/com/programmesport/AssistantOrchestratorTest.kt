package com.programmesport

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class AssistantOrchestratorTest {
    private val now = Instant.parse("2026-09-19T12:00:00Z").toEpochMilli()
    @Test fun `model cannot request arbitrary network or attach permission fields`() {
        for (json in listOf(
            """{"tools":[{"name":"fetch","arguments":{"url":"https://example.org"}}]}""",
            """{"tools":[{"name":"report_pain","arguments":{"zone":"hanche","approved":true}}]}""")) {
            assertThrows(IllegalArgumentException::class.java) { AssistantOrchestrator.decode(json) }
        }
    }

    @Test fun `multi intent plan binds existing run without inventing intensity or creating another event`() {
        val plan = AssistantOrchestrator.decode("""{"tools":[
            {"name":"report_pain","arguments":{"zone":"hanche","intensity":null,"date":"2026-09-19"}},
            {"name":"log_activity","arguments":{"sport":"run","distance_m":15000,"date":"2026-09-18"}},
            {"name":"analyse_training","arguments":{"query":"mobilité compatible"}}]}""")
        val activity = Activity("original","run",now-86400000,"UTC",distanceM=15000.0,sources=emptyList())
        val result = AssistantOrchestrator.bind("Déclaration multiple",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),listOf(activity),"fixture")
        assertTrue(result.proposal.issues.isEmpty())
        assertNull((result.proposal.intents[0] as AssistantIntent.PainReport).intensity)
        assertEquals("original",(result.proposal.intents[1] as AssistantIntent.CompletedActivity).canonicalId)
        assertEquals(now-86400000,(result.proposal.intents[1] as AssistantIntent.CompletedActivity).at)
        assertEquals(1,result.analyses.size)
        assertTrue(AssistantSpecialist.HEALTH in result.specialists)
    }

    @Test fun `invented navigation ids are rejected and ambiguous activities are not overwritten`() {
        val plan = AssistantOrchestrator.decode("""{"tools":[
            {"name":"navigate","arguments":{"kind":"program","id":"invented"}},
            {"name":"log_activity","arguments":{"sport":"run","distance_m":15000,"date":"2026-09-18"}}]}""")
        val activity = Activity("a","run",now-86400000,"UTC",distanceM=15000.0,sources=emptyList())
        val result = AssistantOrchestrator.bind("Plusieurs possibilités",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),listOf(activity,activity.copy(id="b")),"fixture")
        assertTrue(result.navigation.isEmpty())
        assertTrue(result.proposal.intents.isEmpty())
        assertEquals(1,result.questions.size)
        assertEquals(1,result.proposal.issues.size)
    }
    @Test fun `historical memory query preserves an old year and unknown dates remain unbounded`() {
        val q = MemoryQuery.fromNaturalText("Retrouve ma blessure de la cheville en 2018", ZoneOffset.UTC)
        assertEquals(setOf("pain"), q.kinds)
        assertEquals("cheville", q.text)
        assertEquals(Instant.parse("2018-01-01T00:00:00Z").toEpochMilli(), q.from)
        assertEquals(Instant.parse("2019-01-01T00:00:00Z").toEpochMilli()-1, q.until)
        assertTrue(MemoryQuery.fromNaturalText("douleur épaule").from < 0)
    }
}
