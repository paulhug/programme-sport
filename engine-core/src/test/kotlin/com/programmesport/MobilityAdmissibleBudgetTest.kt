package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class MobilityAdmissibleBudgetTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(), emptyList(), false, false, emptyList())
    @Test fun mobilityRefusalOffersABudgetThatTheSameEngineActuallyAccepts() {
        val request = SessionOnDemandRequest(kind = SessionKind.MOBILITY, minutes = 15, at = now)
        val before = SessionOnDemand.proposeExplained(pack, input, now, request)
        val cause = before.refusals.single { it.code == SportReasons.Code.BUDGET_TOO_SHORT }
        val required = requireNotNull(cause.facts.requiredMinutes)
        assertTrue("La durée réellement annoncée $required doit dépasser les 15 minutes refusées", required > 15)
        val after = SessionOnDemand.propose(pack, input, now, request.copy(minutes = required))
        assertTrue("La durée réellement annoncée $required doit être admise : ${after.blockers}", after.acceptable())
        val plan = requireNotNull(after.plan)
        assertTrue(plan.estimatedMinutes <= required)
        assertTrue(plan.plan.steps.map { it.block }.containsAll(setOf(Block.WARMUP, Block.MAIN, Block.COOLDOWN)))
        assertEquals(emptyList<Activity>(), input.activities)
    }
    @Test fun choosingSixteenMinutesEitherSucceedsOrOffersAReallyLongerFeasibleBudget() {
        val request = SessionOnDemandRequest(kind = SessionKind.MOBILITY, minutes = 16, at = now)
        val result = SessionOnDemand.proposeExplained(pack, input, now, request)
        if (result.proposal.acceptable()) return
        val required = result.refusals.single { it.code == SportReasons.Code.BUDGET_TOO_SHORT }.facts.requiredMinutes
        if (required == null) assertTrue(result.refusals.all { it.alternative?.action != SportReasons.Action.REQUEST_AT_LEAST_MINUTES })
        else {
            assertTrue(required > 16)
            assertTrue(SessionOnDemand.propose(pack, input, now, request.copy(minutes = required)).acceptable())
        }
    }
}
