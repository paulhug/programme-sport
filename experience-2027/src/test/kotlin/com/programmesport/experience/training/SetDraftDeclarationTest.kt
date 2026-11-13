package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Real source preparation, reducer timing and explicit builds; prescriptions never supply a feeling. */
class SetDraftDeclarationTest {
    private val at = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val step = Step("step", "bench", Block.MAIN, 2, reps = 8, rest = 90, rir = 4,
        load = Load(LoadKind.BAR_TOTAL, 60.0001, "bar20", 20.0), instruction = "", purpose = "")

    @Test fun prescriptionAndPreviousEffortNeverCreateNewRirRpeOrRealRestFacts() {
        val previous = SetResult("previous", step.id, step.exercise, step.block, 1, at.wall, step.load.copy(kg = 55.125),
            reps = 7, rir = 1, realRest = 83, techniqueOk = false, context = "fatigue")
        val draft = SetDraft.seed(step, 2, previous)
        assertTrue(draft.loadFromPrevious)
        assertTrue(draft.preparationFr.contains("série précédente"))
        val recorded = requireNotNull(draft.build("declared", at.wall + 1000))
        assertEquals(55.125, recorded.load.kg!!, 0.0)
        assertNull(recorded.rir); assertNull(recorded.rpe); assertNull(recorded.realRest); assertNull(recorded.techniqueOk)
        assertEquals("normal", recorded.context)
        assertTrue(draft.summaryFr.contains("55,125 kg"))
        val equalLoad = SetDraft.seed(step, 2, previous.copy(load = step.load))
        assertTrue(equalLoad.loadFromPrevious)
        assertTrue(equalLoad.preparationFr.contains("série précédente"))
        assertEquals(step.load, equalLoad.load)
    }

    @Test fun initialPreciseLoadIsAVisibleCandidateAndUnknownEquipmentIsNeverReplacedWithZero() {
        val draft = SetDraft.seed(step, 1, null)
        assertEquals("60,0001", recordedNumberFr(requireNotNull(draft.load.kg)))
        assertTrue(draft.summaryFr.contains("60,0001 kg"))
        assertTrue(draft.preparationFr.contains("cible"))
        val unknown = SetDraft.seed(step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar20")), 1, null)
        assertNull(unknown.load.kg)
        assertNull(unknown.build("unknown", at.wall))
        assertNotNull(unknown.blockerFr)
    }

    @Test fun allAdditionalDeclaredFactsAppearInTheConfirmationAndReachOnlyTheExplicitResult() {
        val draft = SetDraft.seed(step, 1, null).withRpe(7.255).withRealRest(83).withTechnique(false).withContext("pain")
        assertTrue(draft.summaryFr.contains("RPE 7,255"))
        assertTrue(draft.summaryFr.contains("repos réel avant série 1 min 23 s"))
        assertTrue(draft.summaryFr.contains("technique dégradée déclarée"))
        assertTrue(draft.summaryFr.contains("douleur déclarée"))
        val result = requireNotNull(draft.build("explicit", at.wall))
        assertEquals(83, result.realRest); assertEquals(false, result.techniqueOk); assertEquals("pain", result.context)
        assertEquals(7.255, result.rpe!!, 0.0); assertNull(result.rir)
    }

    @Test fun anExpiredOrRebootedTimerNeverBecomesARecordedDurationOrRealRestWithoutValidation() {
        val timed = step.copy(reps = null, seconds = 60)
        val plan = Plan("p", "Consigne chronométrée", "strength", listOf(timed))
        val initial = SessionReducer.start("session", plan, at.wall, at)
        val running = SessionReducer.apply(initial, Action("start-timer", initial.id, ActionKind.START_TIMER, at.wall, at.mono, at.boot))
        for (clock in listOf(at.copy(mono = at.mono + 60_000), at.copy(boot = "reboot"))) {
            val scene = LiveSessions.scene(LiveInputs(running, emptyMap(), ProbeClock(clock.wall, clock.mono, clock.boot)))
            val draft = (scene.focus as Focus.Work).draft
            assertTrue(running.actual.isEmpty())
            assertNull(draft.rir); assertNull(draft.rpe); assertNull(draft.realRest)
            assertEquals(60, draft.seconds)
            assertTrue(draft.preparationFr.contains("minuteu"))
            val manual = requireNotNull(draft.withSeconds(45).build("manual", clock.wall))
            assertEquals(45, manual.seconds)
            assertNull(manual.realRest)
            assertTrue(running.actual.isEmpty())
        }
    }

    @Test fun correctionKeepsOriginalIdentityAndUnknownsEvenWhenThePrescriptionHasMoreDimensions() {
        val recorded = SetResult("source", step.id, step.exercise, step.block, 1, at.wall, step.load, reps = 7, rir = 3)
        val draft = SetDraft.correcting(step.copy(seconds = 90, distanceM = 100.0, rir = 1), recorded)
        assertTrue(draft.preparationFr.contains("série source"))
        val unchanged = requireNotNull(SetCorrection.prepare(draft, draft))
        assertEquals(recorded, unchanged)
        assertNull(unchanged.seconds); assertNull(unchanged.distanceM); assertNull(unchanged.rpe); assertNull(unchanged.realRest)
        val explicitlyChanged = requireNotNull(SetCorrection.prepare(draft, draft.withRpe(8.5)))
        assertEquals(recorded.id, explicitlyChanged.id); assertEquals(recorded.at, explicitlyChanged.at)
        assertEquals(8.5, explicitlyChanged.rpe!!, 0.0); assertNull(explicitlyChanged.rir)
    }

    @Test fun exactDistanceSurvivesPreparationConfirmationResultAndReportWithoutRoundedKilometres() {
        val draft = SetDraft.seed(step.copy(reps = null, distanceM = 1000.0001), 1, null)
        assertTrue(draft.summaryFr.contains("1000,0001 m"))
        val result = requireNotNull(draft.build("precise-distance", at.wall))
        assertEquals(1000.0001, result.distanceM!!, 0.0)
        assertTrue(LiveSessions.setText(result).contains("1000,0001 m"))
        assertTrue(SetResultPhrase.reviewFr(draft).any { it.contains("1000,0001 m") })
        assertNull(result.rpe); assertNull(result.rir); assertNull(result.realRest)
    }
}
