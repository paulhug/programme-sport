package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Reception counterproof only: uses the unchanged owner solver, no alternative allocator. */
class BrickUnequalBudgetReceptionTest {
    @Test fun unequalReferencesAndShortBudgetMustKeepEveryDeclaredPhaseAboveTheSolverMinimum() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val at = now - 86_400_000L
        val goal = Goal("reception-brick", "Enchaînement personnel", "run", "run_5k_seconds", null, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val bike = Activity("reception-bike-history", "bike", at, "UTC", duration = 120 * 60,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC actual bike duration", at = at)))
        val input = Input(listOf(bike), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, coachMaxMinutes = 30))
        val report = BrickPrograms.build(pack, input, now, goal.id)
        if (report.plan == null) {
            assertNull(report.session)
            assertTrue(report.blockers.toString(), report.blockers.any { it.contains("chaque phase à au moins 5 minutes") })
            return
        }
        assertTrue(Coach.estimateMinutes(report.plan!!) <= 30)
        val phases = report.session!!.orderedPhases
        assertEquals(listOf("bike", "run"), phases.map { it.discipline })
        assertTrue("Minimum 5 min announced by the solver was violated after allocation: " +
            phases.joinToString { "${it.discipline}=${it.step.seconds}s" },
            phases.all { it.step.seconds!! >= 5 * 60 })
    }
}
