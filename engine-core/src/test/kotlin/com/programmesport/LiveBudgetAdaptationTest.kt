package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class LiveBudgetAdaptationTest {
    private val pack = ContentPack.load()
    private val foundation = pack.templates.single { it.id == "foundation" }
    private val warm = foundation.steps.first { it.block == Block.WARMUP }
    private val current = foundation.steps.single { it.exercise == "wall_pushup" }
    private val future = foundation.steps.single { it.exercise == "squat" }.copy(sets = 4)
    private val cool = foundation.steps.last { it.block == Block.COOLDOWN }
    private val plan = foundation.copy(steps = listOf(warm, current, future, cool))
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private val start = BenchmarkClock(1_800_000_000_000, 1_000, "SYNTHETIC-boot")
    private val now = start.copy(wall = start.wall + 120_000, mono = start.mono + 120_000)
    private fun session() = SessionReducer.start("SYNTHETIC-budget", plan, start.wall, start).copy(
        current = current.id, stage = Stage.WORK, done = setOf(warm.id))
    private fun propose(s: Session = session(), minutes: Int = 7, basis: LiveBudgetBasis = LiveBudgetBasis.REMAINING,
        at: BenchmarkClock = now, requestedAt: BenchmarkClock = at, i: Input = input) =
        LiveBudgetAdaptation.propose(pack, i, s, minutes, basis, at, requestedAt)

    @Test fun remainingBudgetProducesARealAuditedEditOfFutureWorkOnly() {
        val original = session()
        val proposal = propose(original)
        assertNull(proposal.unavailableFr)
        val edit = requireNotNull(proposal.edit)
        assertEquals(future.id, edit.target)
        assertEquals(2, edit.step!!.sets)
        assertEquals(future.reps, edit.step!!.reps)
        assertTrue(proposal.estimatedRemainingSeconds!! < 420)
        assertEquals(120_000L, proposal.observedMillis)
        assertTrue(LiveSessionEditing.review(pack, input, original, edit, now.wall).isNotEmpty())
        val changed = SessionReducer.apply(original, Action("SYNTHETIC-budget-apply", original.id,
            ActionKind.EDIT_PLAN, now.wall, now.mono, now.boot, edit = edit))
        assertEquals(original.actual, changed.actual)
        assertEquals(current.id, changed.current)
        assertEquals(original.stage, changed.stage)
        assertEquals(current, changed.plan.steps.single { it.id == current.id })
        assertEquals(future, changed.plan.steps.single { it.id == future.id })
        assertEquals(warm, changed.plan.steps.single { it.id == warm.id })
        assertEquals(cool, changed.plan.steps.single { it.id == cool.id })
        assertEquals(future.load, edit.step!!.load)
        assertEquals(future.rest, edit.step!!.rest)
        assertEquals(future.instruction, edit.step!!.instruction)
        assertNull(changed.finished)
    }

    @Test fun totalAndRemainingBudgetsDifferAndCivilClockChangesDoNotChangeObservedTime() {
        val remaining = requireNotNull(propose().edit).step!!
        val total = propose(basis = LiveBudgetBasis.TOTAL)
        assertNotNull(total.edit)
        assertTrue(total.estimatedRemainingSeconds!! < 300)
        assertNotEquals(remaining, total.edit!!.step)
        val shifted = propose(basis = LiveBudgetBasis.TOTAL, at = now.copy(wall = start.wall - 3_600_000))
        assertEquals(total.edit, shifted.edit)
        assertEquals(total.observedMillis, shifted.observedMillis)
        assertNull(propose(minutes = 1, basis = LiveBudgetBasis.TOTAL).edit)
        assertNotNull(propose(minutes = 1, basis = LiveBudgetBasis.TOTAL).unavailableFr)
        assertNull(session().finished)
    }

    @Test fun reviewTimeConsumesTheRemainingBudgetAndAChangedClockOriginRefuses() {
        val initial = propose()
        assertNotNull(initial.edit)
        val oneMillisecondLater = propose(at = now.copy(mono = now.mono + 1, wall = now.wall + 1), requestedAt = now)
        assertEquals(initial.edit, oneMillisecondLater.edit)
        assertNull(oneMillisecondLater.unavailableFr)
        val late = propose(at = now.copy(mono = now.mono + 420_000, wall = now.wall + 420_000), requestedAt = now)
        assertNull(late.edit)
        assertTrue(late.unavailableFr!!.contains("écoulé"))
        val reboot = propose(at = now.copy(boot = "SYNTHETIC-other"), requestedAt = now)
        assertNull(reboot.edit)
        assertTrue(reboot.unavailableFr!!.contains("origine"))
    }

    @Test fun recordedSetsCurrentDraftPrescriptionAndFractionalRestArePreserved() {
        val original = session().let { source -> source.copy(stage = Stage.REST,
            actual = listOf(SetResult("SYNTHETIC-actual", current.id, current.exercise, current.block, 1,
                start.wall + 30_000, current.load, reps = 5, rpe = 8.0)),
            timer = Timer(now.wall, now.mono, now.boot, 45, durationMillis = 44_500)) }
        val proposal = propose(original)
        val edit = requireNotNull(proposal.edit)
        val changed = SessionReducer.apply(original, Action("SYNTHETIC-rest-budget", original.id,
            ActionKind.EDIT_PLAN, now.wall, now.mono, now.boot, edit = edit))
        assertEquals(original.actual, changed.actual)
        assertEquals(original.timer, changed.timer)
        assertEquals(original.current, changed.current)
        assertEquals(original.stage, changed.stage)
        assertEquals(original.plan.steps.first { it.id == current.id }, changed.plan.steps.first { it.id == current.id })
        assertTrue(proposal.estimatedRemainingSeconds!! < 420)
        assertEquals(44_500L, SessionTime.remaining(changed.timer!!, now).millis)
    }

    @Test fun unknownTimingAndUnknownPaceAreNeverReplacedWithInventedNumbers() {
        val legacy = session().copy(timing = null)
        assertNull(propose(legacy, basis = LiveBudgetBasis.TOTAL).edit)
        assertTrue(propose(legacy, basis = LiveBudgetBasis.TOTAL).unavailableFr!!.contains("inconnue"))
        assertNotNull(propose(legacy).edit) // Un budget restant explicite ne nécessite aucun total inventé.
        val distance = future.copy(reps = null, distanceM = 1000.0, paceHigh = null)
        val noPace = session().copy(plan = plan.copy(steps = plan.steps.map { if (it.id == future.id) distance else it }))
        assertNull(propose(noPace).edit)
        assertTrue(propose(noPace).unavailableFr!!.contains("allure"))
        val unknownRest = session().copy(stage = Stage.REST, timer = Timer(now.wall, now.mono, "other", 60))
        assertNull(propose(unknownRest).edit)
        assertTrue(propose(unknownRest).unavailableFr!!.contains("repos"))
    }

    @Test fun prerequisitesSpecificWarmupSafetyAndImpossibleBudgetsCannotBeBypassed() {
        val dependent = cool.copy(dependsOn = setOf(future.id))
        val linked = session().copy(plan = plan.copy(steps = plan.steps.map { if (it.id == cool.id) dependent else it }))
        assertNull(propose(linked).edit)
        val preparation = warm.copy(id = "SYNTHETIC-specific", prepares = future.id)
        val target = future.copy(dependsOn = setOf(preparation.id))
        val withPreparation = session().copy(plan = plan.copy(steps = listOf(warm, current, preparation, target, cool)))
        assertNull(propose(withPreparation).edit)
        val pain = input.copy(pain = listOf(Pain("SYNTHETIC-pain", "lower", "both", 4, start.wall,
            "test", setOf("zone"), redFlag = true)))
        assertNull(propose(i = pain).edit)
        assertNull(propose(minutes = 1).edit)
        assertNotNull(propose(minutes = 1).unavailableFr)
        assertNull(propose(session().copy(finished = now.wall)).edit)
        assertFalse(LiveBudgetAdaptation.validMinutes(0))
        assertFalse(LiveBudgetAdaptation.validMinutes(1441))
        assertNull(propose(minutes = 30).edit)
        assertNull(propose(minutes = 30).unavailableFr)
    }

    @Test fun anExpiredWorkTimerDoesNotCountAsPerformedDoseAndLinkedDoseFieldsAreNotSplit() {
        val exercise = pack.exercises.single { it.id == "front_plank" }
        val timed = Step("SYNTHETIC-timed-current", exercise.id, Block.CORE, 1, seconds = 60, rest = 60,
            instruction = exercise.technique.execution, purpose = "Travail chronométré synthétique")
        val original = session().copy(current = timed.id,
            plan = plan.copy(steps = listOf(warm, timed, future, cool)),
            workTimer = Timer(start.wall, start.mono, start.boot, 60))
        assertEquals(0L, SessionTime.remaining(original.workTimer!!, now).millis)
        val proposal = propose(original)
        assertNotNull(proposal.edit)
        assertEquals(propose(original.copy(workTimer = null)).edit, proposal.edit)
        val changed = SessionReducer.apply(original, Action("SYNTHETIC-preserve-expired", original.id,
            ActionKind.EDIT_PLAN, now.wall, now.mono, now.boot, edit = proposal.edit))
        assertEquals(original.workTimer, changed.workTimer)
        assertEquals(timed, changed.plan.steps.single { it.id == timed.id })
        assertTrue(changed.actual.isEmpty())
        assertNull(changed.finished)
        val linked = future.copy(sets = 1, reps = 40, seconds = 400)
        val linkedSession = session().copy(plan = plan.copy(steps = listOf(warm, current, linked, cool)))
        val refused = propose(linkedSession, minutes = 7)
        assertNull(refused.edit)
        assertNotNull(refused.unavailableFr)
        assertEquals(linked, linkedSession.plan.steps.single { it.id == linked.id })
    }
}
