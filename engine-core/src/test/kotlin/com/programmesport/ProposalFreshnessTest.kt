package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/** Le journal relu à l'instant de la proposition, pas à l'horloge de l'écran. */
class ProposalFreshnessTest {
    private val now = Instant.parse("2026-10-12T08:00:00Z").toEpochMilli()
    private val pack = ContentPack.load()

    private fun goal(loadKg: Double) = Goal(
        id = "g1", name = "Squat", quality = "strength", metric = "general_g1", target = null, unit = "qualité",
        priority = 1.0, deadline = null, status = GoalStatus.ACTIVE, created = now, modified = now,
        exerciseTarget = ExerciseGoalSpec("squat", GoalMeasure.LOAD, Load(LoadKind.BAR_TOTAL, loadKg, "bar", 20.0), reps = 5),
    )

    private fun input(loadKg: Double) = Input(emptyList(), listOf(goal(loadKg)), emptyList(), emptyList(), Settings())

    @Test fun sameJournalAtTheDecisionInstantStaysCurrent() {
        val journal = input(60.0)
        val stamp = ProposalFreshness.stamp(Coach.build(pack, journal, emptyList(), now), pack, journal, emptyList(), now)
        assertFalse(ProposalFreshness.changed(stamp, pack, journal, emptyList()))
        assertNotEquals(stamp.inputsDigest, SportInputDigest.inputsDigest(pack, journal, emptyList(), now + 60_000))
    }

    @Test fun aDifferentExerciseLoadExpiresTheProposal() {
        val stamp = ProposalFreshness.stamp(Coach.build(pack, input(60.0), emptyList(), now), pack, input(60.0), emptyList(), now)
        assertEquals(16, stamp.inputsDigest.length)
        assertTrue(ProposalFreshness.changed(stamp, pack, input(65.0), emptyList()))
    }
}
