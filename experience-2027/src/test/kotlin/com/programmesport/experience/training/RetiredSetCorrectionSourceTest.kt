package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

/** Exact correction APIs on a retired source; no inferred mapping to the new current step. */
class RetiredSetCorrectionSourceTest {
    private val clock = BenchmarkClock(1800000000000, 10000, "retired-correction")
    private fun old(load: Load) = Step("old", "bench", Block.MAIN, 3, reps = 8, seconds = 45, rest = 90,
        load = load, instruction = "", purpose = "")
    private fun act(s: Session, tick: Int, kind: ActionKind, result: SetResult? = null, target: String? = null, edit: PlanEdit? = null) =
        SessionReducer.apply(s, Action("act-$tick", s.id, kind, clock.wall + tick * 1000, clock.mono + tick * 1000, clock.boot, result, target, edit))
    private fun changed(load: Load): Session {
        val source = old(load)
        val s = SessionReducer.start("session", Plan("plan", "Source synthétique", "strength", listOf(source)), clock.wall, clock)
        val fact = SetResult("old-fact", source.id, source.exercise, source.block, 1, clock.wall + 1000, load,
            reps = 6, rpe = 7.125, realRest = 73)
        val recorded = act(s, 1, ActionKind.VALIDATE, fact)
        val replacement = Step("replacement", "wall_pushup", Block.MAIN, 2, reps = 6, rest = 90,
            instruction = "", purpose = "")
        return act(recorded, 2, ActionKind.EDIT_PLAN, edit = PlanEdit(PlanEditKind.REPLACE, source.id, replacement))
    }
    private fun seed(s: Session): SetDraft {
        val scene = LiveSessions.scene(LiveInputs(s, emptyMap(), ProbeClock(clock.wall + 10000, clock.mono + 10000, clock.boot)))
        val fact = requireNotNull(scene.lastSet).result
        return SetDraft.correcting(s.plan.steps.single { it.id == fact.step }, fact)
    }

    @Test fun historicalBarCorrectionKeepsRawIdentityTareEffortAndRestWhileTheNewWorkStaysIndependent() {
        val replaced = changed(Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125))
        val original = replaced.actual.single()
        val ready = act(replaced, 3, ActionKind.READY)
        val liveBefore = LiveSessions.scene(LiveInputs(ready, emptyMap(), ProbeClock(clock.wall + 10000, clock.mono + 10000, clock.boot)))
        val work = liveBefore.focus as Focus.Work
        val humanNewDraft = work.draft.withReps(5).withRpe(6.125)
        val historical = seed(ready)
        assertEquals(original.id, historical.originId); assertEquals(original.at, historical.originAt)
        assertEquals(original.load, historical.load); assertEquals(73, historical.realRest)
        assertEquals(7.125, historical.rpe!!, 0.0); assertNull(historical.seconds)
        val edit = SetCorrection.rest(SetCorrection.rpe(SetCorrection.load(historical, "50,0625"), "8,125"), "71")
        val result = requireNotNull(SetCorrection.prepare(historical, edit))
        val corrected = act(ready, 4, ActionKind.EDIT_RESULT, result, original.id)
        assertEquals(original.copy(load = original.load.copy(kg = 50.0625), rpe = 8.125, realRest = 71), corrected.actual.single())
        assertEquals(ready.plan, corrected.plan); assertEquals(ready.current, corrected.current)
        assertEquals(ready.timer, corrected.timer); assertEquals(ready.workTimer, corrected.workTimer)
        assertTrue(original.step in corrected.retired)
        val live = LiveSessions.scene(LiveInputs(corrected, emptyMap(), ProbeClock(clock.wall + 10000, clock.mono + 10000, clock.boot)))
        assertFalse(live.actions.undoLast); assertFalse(original.step in live.actions.resetSteps)
        assertEquals(work, live.focus as Focus.Work)
        val newFact = requireNotNull(humanNewDraft.build("new-fact", clock.wall + 5000))
        assertEquals("wall_pushup", newFact.exercise); assertEquals(1, newFact.ordinal)
        assertEquals(Load(LoadKind.BODYWEIGHT), newFact.load)
        assertNull(newFact.realRest); assertNull(newFact.seconds); assertNull(newFact.rir)
        assertEquals(6.125, newFact.rpe!!, 0.0)
        val recorded = act(corrected, 5, ActionKind.VALIDATE, newFact)
        val finished = act(recorded, 6, ActionKind.ABORT)
        val report = TrainingReports.of(finished, emptyMap(), DurationView.Unknown("origine non fournie"), ZoneOffset.UTC)
        val oldLine = report.lines.single { it.stepId == original.step }
        assertEquals(LineStatus.RETIRED, oldLine.status)
        assertEquals(listOf(original.id), oldLine.sets.map { it.resultId })
        assertTrue(oldLine.sets.single().actualFr.contains("50,0625"))
        assertEquals(listOf(newFact.id), report.lines.single { it.stepId == newFact.step }.sets.map { it.resultId })
        assertEquals(listOf(result, newFact), finished.actual)
    }

    @Test fun aDifferentCurrentStepCannotBecomeTheCorrectionIdentityEvenWhenTheSameResultIdIsCopied() {
        val replaced = changed(Load(LoadKind.PAIR, 12.0625, "dumbbells"))
        val original = replaced.actual.single()
        val historical = seed(replaced)
        val wrong = SetDraft.correcting(replaced.plan.steps.single { it.id == replaced.current }, original)
        assertNull(SetCorrection.prepare(historical, wrong.withReps(5)))
        val rejected = runCatching { act(replaced, 3, ActionKind.EDIT_RESULT, original.copy(step = replaced.current!!), original.id) }
        assertTrue(rejected.isFailure)
        assertEquals(listOf(original), replaced.actual)
        val revised = requireNotNull(SetCorrection.prepare(historical, historical.withReps(5)))
        val corrected = act(replaced, 3, ActionKind.EDIT_RESULT, revised, original.id)
        assertEquals(original.copy(reps = 5), corrected.actual.single())
        assertEquals(12.0625, corrected.actual.single().load.kg!!, 0.0)
        assertEquals(LoadKind.PAIR, corrected.actual.single().load.kind)
        assertNull(corrected.actual.single().load.tare)
    }

    @Test fun aNamedHistoricalBandCanBeCorrectedWithoutMassConversionOrFillingPrescribedTime() {
        val replaced = changed(Load(LoadKind.BAND, equipment = "band", band = "rouge réellement utilisée"))
        val historical = seed(replaced)
        val old = replaced.actual.single()
        val prepared = requireNotNull(SetCorrection.prepare(historical, historical.withBand("bleue réellement utilisée")))
        val corrected = act(replaced, 3, ActionKind.EDIT_RESULT, prepared, old.id)
        assertEquals(old.copy(load = old.load.copy(band = "bleue réellement utilisée")), corrected.actual.single())
        assertNull(prepared.load.kg); assertNull(prepared.load.tare); assertNull(prepared.seconds)
        assertEquals(73, prepared.realRest); assertEquals(7.125, prepared.rpe!!, 0.0)
        assertEquals(replaced.plan, corrected.plan); assertEquals(replaced.timer, corrected.timer)
        assertTrue(old.step in corrected.retired)
    }
}
