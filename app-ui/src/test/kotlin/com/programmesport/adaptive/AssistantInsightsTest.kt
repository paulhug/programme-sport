package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class AssistantInsightsTest {
    @Test fun `empty journal produces neither a diagnosis nor a fabricated result`() {
        val pack=ContentPack.load();val state=Snapshot(emptyList(),true);val now=1_800_000_000_000L
        val interpretation=AssistantInterpretation(AssistantProposal("analyse",emptyList(),emptyList()),
            specialists=setOf(AssistantSpecialist.HEALTH,AssistantSpecialist.RECOVERY,AssistantSpecialist.PROGRESS))
        val analysis=Coach.build(pack,state.input(pack),emptyList(),now)
        val result=assistantInsights(state,pack,interpretation,analysis,now)
        assertEquals(3,result.size)
        assertTrue(result.all {it.evidence.isEmpty()})
        assertTrue(result.first {it.specialist==AssistantSpecialist.HEALTH}.lines.single().contains("ne prouve pas"))
        assertTrue(result.first {it.specialist==AssistantSpecialist.PROGRESS}.lines.single().contains("Aucun objectif"))
    }
}
