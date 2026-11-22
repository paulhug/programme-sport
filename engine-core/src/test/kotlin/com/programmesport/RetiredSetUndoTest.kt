package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RetiredSetUndoTest {
    private val pack = ContentPack.load()
    private val base = pack.templates.single { it.id == "foundation" }
    private val step = base.steps.first { it.block == Block.MAIN }.copy(sets = 4, reps = 8, rir = 4, rest = 90)
    private val plan = base.copy(steps = base.steps.map { if (it.id == step.id) step else it })
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private val wall = 1_800_000_000_000L
    private fun command(s: Session, kind: ActionKind, mono: Long, result: SetResult? = null, target: String? = null, edit: PlanEdit? = null) =
        Action("action-${s.actions.size}", s.id, kind, wall + mono - 1000, mono, "SYNTHETIC-boot", result, target, edit)
    private fun recorded(): Session {
        val initial = SessionReducer.start("SYNTHETIC-retired", plan, wall, BenchmarkClock(wall, 1000, "SYNTHETIC-boot"))
            .copy(current = step.id, stage = Stage.WORK, done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
        val result = SetResult("SYNTHETIC-record", step.id, step.exercise, step.block, 1, wall + 1000, step.load, reps = 8, rir = 1)
        return SessionReducer.apply(initial, command(initial, ActionKind.VALIDATE, 2000, result))
    }
    private fun adapted(): Session {
        val before = recorded()
        val edit = requireNotNull(LiveAdaptation.propose(pack, input, before, LiveAdaptationSignal.FATIGUE, wall + 1500).edit)
        return SessionReducer.apply(before, command(before, ActionKind.EDIT_PLAN, 2500, edit = edit))
    }

    @Test fun undoingARetiredRecordedSetCannotReactivateItsOldPrescriptionBesideTheReplacement() {
        val source = adapted()
        val actual = source.actual.single()
        assertTrue(actual.step in source.retired)
        assertNotEquals(actual.step, source.current)
        val replacement = source.plan.steps.single { it.id == source.current }
        assertEquals(2, replacement.sets)
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(source, command(source, ActionKind.UNDO_LAST, 2600))
        }
        assertEquals(listOf(actual), source.actual)
        assertTrue(actual.step in source.retired)
        assertEquals(replacement, source.plan.steps.single { it.id == source.current })
        assertTrue(LiveSessionEditing.canUndo(source))
    }

    @Test fun correctingARetiredSetKeepsTheRemainingPlanAndTheSameRestTimer() {
        val source = adapted()
        val original = source.actual.single()
        val corrected = original.copy(reps = 7, rir = 4)
        val result = SessionReducer.apply(source, command(source, ActionKind.EDIT_RESULT, 3000, corrected, original.id))
        assertEquals(listOf(corrected), result.actual)
        assertEquals(original.id, result.actual.single().id)
        assertEquals(original.at, result.actual.single().at)
        assertEquals(original.load, result.actual.single().load)
        assertEquals(source.plan, result.plan)
        assertEquals(source.current, result.current)
        assertEquals(source.retired, result.retired)
        assertEquals(source.timer, result.timer)
        assertEquals(89_000L, SessionTime.remaining(result.timer!!, BenchmarkClock(wall + 2000, 3000, "SYNTHETIC-boot")).millis)
        assertEquals(2000L, SessionTime.reading(result, BenchmarkClock(wall + 2000, 3000, "SYNTHETIC-boot")).exactMillis)
        assertFalse(LiveSessionEditing.canUndo(result))
        assertThrows(IllegalArgumentException::class.java) { SessionReducer.apply(result, command(result, ActionKind.UNDO_LAST, 3500)) }
    }

    @Test fun explicitlyUndoingTheLatestAdaptationFirstMakesOrdinarySetUndoAvailableWithoutDuplicatingDose() {
        val source = adapted()
        val restored = SessionReducer.apply(source, command(source, ActionKind.UNDO_PLAN_EDIT, 3000))
        assertEquals(recorded().plan, restored.plan)
        assertTrue(restored.retired.isEmpty())
        assertEquals(recorded().actual, restored.actual)
        assertEquals(recorded().timer, restored.timer)
        val undone = SessionReducer.apply(restored, command(restored, ActionKind.UNDO_LAST, 3500))
        assertTrue(undone.actual.isEmpty())
        assertEquals(plan, undone.plan)
        assertEquals(step.id, undone.current)
        assertEquals(4, undone.plan.steps.single { it.id == step.id }.sets)
        assertEquals(Stage.TRANSITION, undone.stage)
        assertNull(undone.timer)
        assertNull(undone.workTimer)
        assertEquals(2500L, SessionTime.reading(undone, BenchmarkClock(wall + 2500, 3500, "SYNTHETIC-boot")).exactMillis)
        assertNull(undone.finished)
    }

    @Test fun resettingARetiredStepRefusesWithoutChangingItsFactsReplacementOrRestTimer() {
        val source = adapted()
        val original = source.actual.single()
        val replacement = source.plan.steps.single { it.id == source.current }
        assertThrows(IllegalArgumentException::class.java) {
            SessionReducer.apply(source, command(source, ActionKind.RESET_STEP, 3000, target = original.step))
        }
        assertEquals(listOf(original), source.actual)
        assertTrue(original.step in source.retired)
        assertEquals(replacement, source.plan.steps.single { it.id == source.current })
        assertEquals(2, replacement.sets)
        assertNotNull(source.timer)
        assertEquals(89_000L, SessionTime.remaining(source.timer!!, BenchmarkClock(wall + 2000, 3000, "SYNTHETIC-boot")).millis)
        assertTrue(LiveSessionEditing.canUndo(source))
    }

    @Test fun explicitlyResettingAnOrdinaryActiveStepStillWorksAndKeepsMeasuredSessionTime() {
        val source = recorded()
        val reset = SessionReducer.apply(source, command(source, ActionKind.RESET_STEP, 2500, target = step.id))
        assertTrue(reset.actual.isEmpty())
        assertEquals(source.plan, reset.plan)
        assertTrue(reset.retired.isEmpty())
        assertEquals(step.id, reset.current)
        assertEquals(Stage.TRANSITION, reset.stage)
        assertNull(reset.timer)
        assertNull(reset.workTimer)
        assertEquals(ActionKind.RESET_STEP.name, reset.corrections.last().kind)
        assertEquals(1500L, SessionTime.reading(reset, BenchmarkClock(wall + 1500, 2500, "SYNTHETIC-boot")).exactMillis)
        assertNull(reset.finished)
    }

    @Test fun aTimedReplacementAndCorrectionKeepTheFractionalRestAfterPauseAndResume() {
        val warm = base.steps.first { it.block == Block.WARMUP }.copy(seconds = 10, rest = 0)
        val exercise = pack.exercises.single { it.id == "front_plank" }
        val timed = Step("SYNTHETIC-timed", exercise.id, Block.CORE, 4, seconds = 60, rest = 90,
            instruction = exercise.technique.execution, purpose = "Travail synthétique", dependsOn = setOf(warm.id))
        var session = SessionReducer.start("SYNTHETIC-timed-retired", base.copy(steps = listOf(warm, timed)), wall,
            BenchmarkClock(wall, 1000, "SYNTHETIC-boot"))
        val warmResult = SetResult("warm", warm.id, warm.exercise, warm.block, 1, wall + 1000, warm.load, seconds = 10)
        session = SessionReducer.apply(session, command(session, ActionKind.VALIDATE, 2000, warmResult))
        session = SessionReducer.apply(session, command(session, ActionKind.READY, 2500))
        session = SessionReducer.apply(session, command(session, ActionKind.START_TIMER, 3000))
        assertEquals(0L, SessionTime.remaining(session.workTimer!!, BenchmarkClock(wall + 62000, 63000, "SYNTHETIC-boot")).millis)
        assertEquals(listOf(warmResult), session.actual)
        val actual = SetResult("timed", timed.id, timed.exercise, timed.block, 1, wall + 62000, timed.load, seconds = 60, rpe = 8.0)
        session = SessionReducer.apply(session, command(session, ActionKind.VALIDATE, 63000, actual))
        session = SessionReducer.apply(session, command(session, ActionKind.PAUSE, 63750))
        assertEquals(89_250L, session.timer!!.frozenMillis)
        session = SessionReducer.apply(session, command(session, ActionKind.RESUME, 80000))
        val rest = session.timer
        val edit = requireNotNull(LiveAdaptation.propose(pack, input, session, LiveAdaptationSignal.FATIGUE, wall + 79250).edit)
        session = SessionReducer.apply(session, command(session, ActionKind.EDIT_PLAN, 80250, edit = edit))
        val replacement = session.current
        assertTrue(timed.id in session.retired)
        assertEquals(2, edit.step!!.sets)
        assertEquals(rest, session.timer)
        session = SessionReducer.apply(session, command(session, ActionKind.EDIT_RESULT, 80750,
            actual.copy(seconds = 65), actual.id))
        assertEquals(replacement, session.current)
        assertEquals(rest, session.timer)
        assertEquals(88_500L, SessionTime.remaining(session.timer!!, BenchmarkClock(wall + 79750, 80750, "SYNTHETIC-boot")).millis)
        assertEquals(79_750L, SessionTime.reading(session, BenchmarkClock(wall + 79750, 80750, "SYNTHETIC-boot")).exactMillis)
        assertEquals(warmResult, session.actual.first())
        assertEquals(actual.id, session.actual.last().id)
        assertEquals(actual.at, session.actual.last().at)
        assertEquals(65, session.actual.last().seconds)
        assertNull(session.workTimer)
        assertNull(session.finished)
    }
}
