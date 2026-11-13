package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class LiveAdaptationTest {
    private val pack = ContentPack.load()
    private val plan = pack.templates.first { it.id == "foundation" }
    private val target = plan.steps.first { it.block == Block.MAIN }.copy(sets = 4, reps = 8, rir = 4)
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private fun session(step: Step = target): Session {
        val p = plan.copy(steps = plan.steps.map { if (it.id == target.id) step else it })
        return SessionReducer.start("live", p, 1000).copy(current = step.id, stage = Stage.WORK,
            done = p.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
    }
    private fun propose(s: Session, signal: LiveAdaptationSignal = LiveAdaptationSignal.TOO_HARD,
        i: Input = input) = LiveAdaptation.propose(pack, i, s, signal, 3000)

    @Test fun difficultSetLowersOnlyFutureRepetitionsAndRequiresTheAuditedEditPath() {
        val original = session()
        val proposal = propose(original)
        assertNull(proposal.unavailableFr)
        val edit = requireNotNull(proposal.edit)
        val step = requireNotNull(edit.step)
        assertEquals(PlanEditKind.REPLACE, edit.kind)
        assertEquals(target.id, edit.target)
        assertEquals(6, step.reps)
        assertEquals(4, step.sets)
        assertEquals(target.load, step.load)
        assertEquals(target.rest, step.rest)
        assertEquals(original, session())
        assertTrue(proposal.factsFr.any { "trop dur" in it })
        assertTrue(LiveSessionEditing.review(pack, input, original, edit, 3000).isNotEmpty())
    }

    @Test fun fatigueAccountsForCompletedSetsAndPreservesTheirFactsAndPrescription() {
        val result = SetResult("r", target.id, target.exercise, target.block, 1, 2000,
            target.load, reps = 8, rir = 4, techniqueOk = true)
        val original = session().copy(actual = listOf(result), stage = Stage.REST,
            timer = Timer(2000, 2000, "boot", 90))
        val edit = requireNotNull(propose(original, LiveAdaptationSignal.FATIGUE).edit)
        assertEquals(2, edit.step!!.sets)
        assertEquals(target.reps, edit.step!!.reps)
        val changed = SessionReducer.apply(original,
            Action("adapt", original.id, ActionKind.EDIT_PLAN, 3000, 3000, "boot", edit = edit))
        assertEquals(original.actual, changed.actual)
        assertEquals(target, changed.plan.steps.first { it.id == target.id })
        assertEquals(original.timer, changed.timer)
        assertTrue(target.id in changed.retired)
        assertEquals(original.actual, SessionReducer.activity(changed.copy(finished = 4000), "UTC").sets)
        assertEquals(2, changed.plan.steps.first { it.id == changed.current }.sets)
    }

    @Test fun secondsDistancesAndMinimalRepetitionsStayPositiveAndNeverIncrease() {
        for (step in listOf(target.copy(reps = null, seconds = 20),
            target.copy(reps = null, distanceM = 100.0), target.copy(reps = 1))) {
            val proposal = propose(session(step))
            // Unsupported catalogue dose modes are rejected by the same prescription validator.
            proposal.edit?.step?.let { reduced ->
                assertTrue(reduced.sets <= step.sets)
                reduced.reps?.let { assertTrue(it in 1..step.reps!!) }
                reduced.seconds?.let { assertTrue(it in 1..step.seconds!!) }
                reduced.distanceM?.let { assertTrue(it > 0 && it <= step.distanceM!!) }
            }
        }
        val minimal = session(target.copy(sets = 1, reps = 1))
        assertNull(propose(minimal).edit)
        assertTrue(propose(minimal).unavailableFr!!.contains("minimale"))
    }

    @Test fun safetyRestrictionsAndClosedSessionsCannotBecomeAnAdaptation() {
        val pain = input.copy(pain = listOf(Pain("pain", "lower", "both", 4, 1000,
            "test", setOf("zone"), redFlag = true)))
        assertNull(propose(session(), i = pain).edit)
        assertNotNull(propose(session(), i = pain).unavailableFr)
        assertNull(propose(session().copy(finished = 2000)).edit)
        assertNull(propose(session().copy(stage = Stage.PAUSED)).edit)
        assertNull(LiveAdaptation.propose(pack, input, session(), LiveAdaptationSignal.FATIGUE, 999).edit)
    }

    @Test fun adaptationDoesNotBypassAnUnfinishedSpecificPreparationOrBreakDependencies() {
        val warm = plan.steps.first { it.block == Block.WARMUP }.copy(id = "specific", prepares = target.id)
        val linked = target.copy(dependsOn = setOf(warm.id))
        val s = session(linked).copy(plan = plan.copy(steps = listOf(warm, linked)), done = emptySet())
        assertNull(propose(s).edit)
        val prerequisite = session().let { current -> current.copy(plan = current.plan.copy(
            steps = current.plan.steps.map { if (it.id != target.id && it.block == Block.MAIN)
                it.copy(dependsOn = setOf(target.id)) else it })) }
        assertNull(propose(prerequisite).edit)
    }

    @Test fun repeatedAdaptationUsesOnlyTheCurrentRemainingStepAndNeverResurrectsRetiredWork() {
        val original=session()
        val first=requireNotNull(propose(original).edit)
        val changed=SessionReducer.apply(original,
            Action("first",original.id,ActionKind.EDIT_PLAN,3000,3000,"boot",edit=first))
        val second=requireNotNull(LiveAdaptation.propose(pack,input,changed,
            LiveAdaptationSignal.TOO_HARD,4000).edit)
        assertEquals(first.step!!.id,second.target)
        assertNotEquals(first.step!!.id,second.step!!.id)
        val again=SessionReducer.apply(changed,
            Action("second",changed.id,ActionKind.EDIT_PLAN,4000,4000,"boot",edit=second))
        assertEquals(setOf(target.id,first.step!!.id),again.retired)
        assertEquals(original.actual,again.actual)
        assertTrue(second.step!!.reps!!<first.step!!.reps!!)
    }
}
