package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class TrajectoryWeeklyBudgetReviewTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T09:00:00Z").toEpochMilli()
    private val facts = UserTrajectoryFacts(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = "UTC", weeklyMinutes = mapOf(1 to 30))))
    private val budget = ReplaceWeeklyMinutesHypothesis("budget", "Autres temps", mapOf(2 to 30, 5 to 45))

    private fun reading(hypothesis: TrajectoryHypothesis = budget): Pair<SimulationRequest, SimulationReport> {
        val request = SimulationRequest(facts, listOf(hypothesis), now, 14)
        return request to TrajectorySimulator.simulate(pack, request)
    }
    private fun prepare(pair: Pair<SimulationRequest, SimulationReport>, current: UserTrajectoryFacts = facts,
        id: String = pair.first.hypotheses.single().id) =
        TrajectoryWeeklyBudgetReview.prepare(pair.first, pair.second, id, current)
    private fun refused(value: TrajectoryWeeklyBudgetReview.Result) = assertTrue(value.toString(), value is TrajectoryWeeklyBudgetReview.Refused)

    @Test fun exactDistributionBecomesOnlyExistingBudgetRequestWithoutMutatingFacts() {
        val pair = reading()
        val ready = prepare(pair) as TrajectoryWeeklyBudgetReview.Ready
        assertEquals(mapOf(2 to 30, 5 to 45), ready.request.minutes)
        assertEquals(mapOf(1 to 30), facts.input.settings.weeklyMinutes)
        assertFalse(ready.card.persisted)
        assertTrue(TrajectoryAdoption.verify(ready.card, facts, now, 14).matches)
    }
    @Test fun sourceChangedAfterCalculationCannotPrepareReview() {
        val pair = reading()
        refused(prepare(pair, facts.copy(input = facts.input.copy(settings = facts.input.settings.copy(coachMaxMinutes = 25)))))
        refused(prepare(pair, facts.copy(input = facts.input.copy(equipment = facts.input.equipment.mapIndexed { index, gear ->
            if (index == 0) gear.copy(tare = (gear.tare ?: 0.0) + 1.0) else gear
        }))))
    }
    @Test fun bundleAndOtherHypothesesAreNeverPartiallyAdopted() {
        refused(prepare(reading(BundleHypothesis("bundle", "Deux changements", listOf(budget, SessionBudgetHypothesis("session", "Plafond", 25))))))
        refused(prepare(reading(SessionBudgetHypothesis("session", "Plafond", 25))))
    }
    @Test fun absentAmbiguousOrMismatchedSelectionIsRefused() {
        val pair = reading()
        refused(prepare(pair, id = "absent"))
        refused(prepare(pair.first.copy(hypotheses = listOf(budget, budget)) to pair.second, id = budget.id))
        refused(prepare(pair.first to pair.second.copy(now = now + 1)))
        refused(prepare(pair.first to pair.second.copy(horizonDays = 7)))
        refused(prepare(pair.first.copy(hypotheses = listOf(budget.copy(minutesByDay = mapOf(3 to 75)))) to pair.second))
    }
    @Test fun refusedOrMissingArmCannotPrepareReview() {
        val pair = reading()
        refused(prepare(pair.first to pair.second.copy(arms = emptyList())))
        refused(prepare(pair.first to pair.second.copy(arms = pair.second.arms.map { it.copy(accepted = false, refusal = "Refus") })))
    }
    @Test fun invalidAndUnchangedBudgetAreRefusedButExplicitClearingIsAllowed() {
        refused(prepare(reading(budget.copy(minutesByDay = mapOf(2 to 0)))))
        refused(prepare(reading(budget.copy(minutesByDay = mapOf(1 to 30)))))
        val cleared = prepare(reading(budget.copy(minutesByDay = null))) as TrajectoryWeeklyBudgetReview.Ready
        assertNull(cleared.request.minutes)
        assertEquals(mapOf(1 to 30), facts.input.settings.weeklyMinutes)
    }
}
