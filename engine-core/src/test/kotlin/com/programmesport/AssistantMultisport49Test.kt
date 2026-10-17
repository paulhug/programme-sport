package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantMultisport49Test {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private fun world(gear:Set<String> = emptySet())=AssistantWorld(pack,
        SessionOnDemandBridge.input(pack,OnDemandLocalFacts(storedEquipment=pack.equipment.filter {it.id in gear}.map {it.copy(confirmed=true)})),
        emptyList(),now=now,zone=ZoneId.of("UTC"))
    @Test fun explicitBikeRequestWithoutSessionKeywordReachesTheRealEngine() {
        val plan=AssistantOnDemand.plan("Je veux faire du vélo fractionné pendant 45 minutes",world(setOf("bike")),emptyList())!!
        val state=AssistantOnDemand.decode(plan.actions.single().target)!!
        assertEquals(SessionKind.BIKE,state.kind)
        assertEquals(MultisportOnDemand.MultisportSessionKind.INTERVALS,state.multisportKind)
        assertNull(state.runKind)
        assertTrue(plan.facts.joinToString(),plan.facts.any {it.contains("perception") || it.contains("conversation")})
        assertTrue(plan.proposal.intents.isEmpty())
    }
    @Test fun swimmingIntervalsGiveTheActualRefusalRatherThanRunningCalibration() {
        val plan=AssistantOnDemand.plan("Je veux faire de la natation fractionnée pendant 40 minutes",world(setOf("pool")),emptyList())!!
        val state=AssistantOnDemand.decode(plan.actions.single().target)!!
        assertEquals(SessionKind.SWIM,state.kind)
        assertTrue(plan.facts.joinToString(),plan.facts.any {it.contains("Fractionné en natation")})
        assertTrue(plan.facts.none {it.contains("Aucun test de course valide")})
    }
}
