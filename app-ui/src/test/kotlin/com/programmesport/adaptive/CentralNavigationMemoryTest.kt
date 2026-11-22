package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CentralNavigationMemoryTest {
    private val plan = Plan("reused-plan-id", "SYNTHETIC plan", "strength", listOf(
        Step("synthetic-step", "pushup", Block.MAIN, 1, reps = 5, rest = 60, instruction = "SYNTHETIC", purpose = "SYNTHETIC")))

    private fun snapshot(vararg plans: Plan): Snapshot = Snapshot(plans.mapIndexed { index, prescription ->
        val session = Session("synthetic-session-$index", prescription, 100, null, finished = 200)
        Entry("synthetic-entry-$index", session.id, "session", 100, 200, "UTC", Codec.json.encodeToString(session))
    }, loaded = true)

    @Test fun recoveryNeverPicksAnArbitraryPrescriptionWhenItsIdHasBeenReusedWithDifferentDoses() {
        val changed = plan.copy(steps = listOf(plan.steps.single().copy(reps = 8)))
        assertNull(centralNavigationPlan(plan.id, snapshot(plan, changed)))
        assertEquals(plan, centralNavigationPlan(plan.id, snapshot(plan, plan)))
        assertNull(centralNavigationPlan("deleted-id", snapshot(plan)))
    }

    @Test fun theSameDataGenerationRetainsRamButAReplacementPurgesPlansDraftsAndSelectedSourceIdentities() {
        val memory = CentralNavigationMemory()
        memory.ensureEpoch(7)
        memory.previewPlan.value = plan
        memory.pendingCreationAnswer.value = "SYNTHETIC unsaved private answer"
        memory.progressSelections.select("ambition-id:series-id", "source-id")
        memory.ensureEpoch(7)
        assertSame(plan, memory.previewPlan.value)
        assertEquals("SYNTHETIC unsaved private answer", memory.pendingCreationAnswer.value)
        memory.ensureEpoch(8)
        assertNull(memory.previewPlan.value)
        assertEquals("", memory.pendingCreationAnswer.value)
        assertTrue(memory.progressSelections.state.value.isEmpty())
    }
}
