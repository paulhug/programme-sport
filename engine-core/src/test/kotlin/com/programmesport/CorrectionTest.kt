package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class CorrectionTest {
    private val plan = ContentPack.load().templates.first()

    private fun act(s: Session, k: ActionKind, target: String? = null) =
        SessionReducer.apply(
            s,
            Action(
                "a${s.actions.size}",
                s.id,
                k,
                100000 + s.actions.size * 1000L,
                1000,
                "boot",
                target = target,
            ),
        )

    private fun validated(): Session {
        val step = plan.steps.first()
        val s = SessionReducer.start("s", plan, 100)
        return SessionReducer.apply(
            s,
            Action(
                "v",
                s.id,
                ActionKind.VALIDATE,
                1000,
                1000,
                "boot",
                SetResult(
                    "r",
                    step.id,
                    step.exercise,
                    step.block,
                    1,
                    1000,
                    step.load,
                    seconds = 123,
                ),
            ),
        )
    }

    @Test
    fun editingAResultPreservesItsTimeTheCurrentStageAndEveryTimer() {
        val before = validated().copy(workTimer = Timer(1000, 1000, "boot", 30, 15))
        val original = before.actual.single()
        val corrected = original.copy(seconds = 150, rir = 2, realRest = 75)
        val action =
            Action(
                "edit",
                before.id,
                ActionKind.EDIT_RESULT,
                9000,
                9000,
                "boot",
                corrected,
                original.id,
            )
        val after = SessionReducer.apply(before, action)
        assertEquals(corrected, after.actual.single())
        assertEquals(before.current, after.current)
        assertEquals(before.stage, after.stage)
        assertEquals(before.timer, after.timer)
        assertEquals(before.workTimer, after.workTimer)
        assertEquals(before.done, after.done)
        assertEquals(original.at, after.actual.single().at)
        assertEquals(9000, after.corrections.single().at)
        assertEquals(after, SessionReducer.apply(after, action))
        val closed = act(before, ActionKind.ABORT)
        val closedCorrection = SessionReducer.apply(closed, action)
        assertEquals(closed.finished, closedCorrection.finished)
        assertEquals(closed.stage, closedCorrection.stage)
    }

    @Test
    fun invalidCorrectionsCannotChangeSeriesIdentityUnitsOrAddImpossibleValues() {
        val before = validated()
        val original = before.actual.single()
        val invalid =
            listOf(
                original.copy(at = original.at + 1),
                original.copy(id = "new"),
                original.copy(perSide = !original.perSide),
                original.copy(ordinal = 2),
                original.copy(load = Load(LoadKind.OBJECT, 5.0, "kb")),
                original.copy(rir = 11),
                original.copy(realRest = -1),
                original.copy(seconds = 0),
            )
        invalid.forEach { r ->
            assertThrows(IllegalArgumentException::class.java) {
                SessionReducer.apply(
                    before,
                    Action(
                        "edit",
                        before.id,
                        ActionKind.EDIT_RESULT,
                        9000,
                        9000,
                        "boot",
                        r,
                        original.id,
                    ),
                )
            }
        }
        assertEquals(123, before.actual.single().seconds)
    }

    @Test
    fun undoPreservesAuditAndReturnsToTheAccidentallyValidatedStep() {
        val before = validated()
        val after = act(before, ActionKind.UNDO_LAST)
        assertTrue(after.actual.isEmpty())
        assertTrue(after.done.isEmpty())
        assertNull(after.timer)
        assertNull(after.workTimer)
        assertEquals(before.current, after.current)
        assertEquals(Stage.TRANSITION, after.stage)
        assertEquals("r", after.corrections.single().target)
        assertTrue(after.actions.contains("v"))
        val ready = act(after, ActionKind.READY)
        assertEquals(Stage.WARMUP, ready.stage)
    }

    @Test
    fun repeatedResetCommandIsIdempotentAndOtherResultsSurvive() {
        val first = validated()
        val step = plan.steps[1]
        val s =
            first.copy(
                actual =
                    first.actual +
                        SetResult(
                            "r2",
                            step.id,
                            step.exercise,
                            step.block,
                            1,
                            1000,
                            step.load,
                            reps = 5,
                            perSide = step.perSide,
                        )
            )
        val a = Action("reset", s.id, ActionKind.RESET_STEP, 10000, 1000, "b", target = s.current)
        val after = SessionReducer.apply(s, a)
        assertEquals(listOf("r2"), after.actual.map { it.id })
        assertEquals(after, SessionReducer.apply(after, a))
    }

    @Test
    fun resettingTheWholeSessionStartsPausedWithANewClock() {
        val closed = act(validated(), ActionKind.ABORT)
        val reset = act(closed, ActionKind.RESET_SESSION)
        assertNull(reset.finished)
        assertTrue(reset.actual.isEmpty())
        assertEquals(Stage.PAUSED, reset.stage)
        assertTrue(reset.started > closed.started)
        assertEquals(closed.plan, reset.plan)
        assertTrue(reset.actions.containsAll(closed.actions))
        assertEquals(Stage.WARMUP, act(reset, ActionKind.RESUME).stage)
    }

    @Test
    fun closedStepCorrectionDoesNotSilentlyReopenSession() {
        val closed = act(validated(), ActionKind.ABORT)
        val reset = act(closed, ActionKind.RESET_STEP, closed.current)
        assertEquals(closed.finished, reset.finished)
        assertTrue(reset.actual.isEmpty())
        assertEquals(Stage.ABORTED, reset.stage)
    }

    @Test
    fun resetDoesNotBypassAnUnfinishedDependency() {
        val a = plan.steps[0]
        val b = plan.steps[1].copy(dependsOn = setOf(a.id))
        val s =
            SessionReducer.start("s", plan.copy(steps = listOf(a, b)), 100)
                .copy(skipped = setOf(b.id))
        val reset = act(s, ActionKind.RESET_STEP, b.id)
        assertEquals(a.id, reset.current)
        assertEquals(a.id, act(reset, ActionKind.READY).current)
    }
}
