package com.programmesport

import org.junit.Assert.*
import org.junit.Test

internal class BudgetSequenceFixture(futureCount: Int = 2) {
    val pack = ContentPack.load()
    val base = pack.templates.single { it.id == "foundation" }
    val warm = base.steps.first { it.block == Block.WARMUP }
    val current = base.steps.single { it.exercise == "wall_pushup" }.copy(rest = 90, dependsOn = setOf(warm.id))
    val futures = (0 until futureCount).map { index ->
        base.steps.single { it.exercise == if (index % 2 == 0) "squat" else "bridge" }.copy(
            id = "SYNTHETIC-future-$index", sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id))
    }
    val cool = base.steps.last { it.block == Block.COOLDOWN }
    val plan = base.copy(steps = listOf(warm, current) + futures + cool)
    val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    val initialClock = BenchmarkClock(1_800_000_000_000, 1000, "SYNTHETIC-budget-boot")
    val clock = initialClock.copy(wall = initialClock.wall + 120_000, mono = initialClock.mono + 120_000)
    val actual = SetResult("SYNTHETIC-current-result", current.id, current.exercise, current.block, 1,
        initialClock.wall + 1000, current.load, reps = 5, rpe = 8.0)
    val source: Session
    init {
        var session = SessionReducer.start("SYNTHETIC-multi-budget", plan, initialClock.wall, initialClock).copy(
            current = current.id, stage = Stage.WORK, done = setOf(warm.id))
        session = SessionReducer.apply(session, Action("record", session.id, ActionKind.VALIDATE,
            initialClock.wall + 1000, 2000, initialClock.boot, actual))
        session = SessionReducer.apply(session, Action("pause", session.id, ActionKind.PAUSE,
            initialClock.wall + 1500, 2500, initialClock.boot))
        source = SessionReducer.apply(session, Action("resume", session.id, ActionKind.RESUME,
            clock.wall, clock.mono, clock.boot))
    }
    fun proposal(session: Session = source, minutes: Int = 12, basis: LiveBudgetBasis = LiveBudgetBasis.REMAINING,
        now: BenchmarkClock = clock, requestedAt: BenchmarkClock = clock) =
        LiveBudgetAdaptation.propose(pack, input, session, minutes, basis, now, requestedAt)
}

class LiveBudgetSequenceRequiredTest {
    @Test fun twoFutureReductionsAreProposedTogetherWhenNoSingleReplacementCanFit() {
        val f = BudgetSequenceFixture()
        val proposal = f.proposal()
        assertEquals("Les deux étapes futures sont nécessaires pour tenir le budget", 2, proposal.edits.size)
        assertNull(proposal.unavailableFr)
        assertNull("Une ancienne UI mono-édit ne doit jamais appliquer seulement le premier", proposal.edit)
        val finalPlan = requireNotNull(proposal.finalPlan)
        assertEquals(f.warm, finalPlan.steps.single { it.id == f.warm.id })
        assertEquals(f.current, finalPlan.steps.single { it.id == f.current.id })
        assertEquals(f.cool, finalPlan.steps.single { it.id == f.cool.id })
        assertTrue("Estimation ${proposal.estimatedRemainingSeconds}", proposal.estimatedRemainingSeconds!! < 720)
        assertEquals(listOf(f.actual), f.source.actual)
        assertEquals(89_500L, SessionTime.remaining(f.source.timer!!, f.clock).millis)
        assertNull(f.source.finished)
    }
}
