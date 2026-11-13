package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SetCorrectionTest {
    private val step = Step("SYNTHETIC-correct-step", "bench", Block.MAIN, 3, reps = 8, seconds = 90,
        load = Load(LoadKind.BAR_TOTAL, 60.0, "SYNTHETIC-historic-bar", 20.0), rest = 120,
        instruction = "Consigne synthétique", purpose = "Source historique")
    private val actual = SetResult("SYNTHETIC-existing", step.id, step.exercise, step.block, 1, 1234,
        step.load.copy(kg = 55.5), reps = 7, rpe = 8.0, techniqueOk = false, context = "light")
    private fun seed() = SetDraft.correcting(step, actual)

    @Test fun preciseCorrectionPreservesIdentityDateSideAndHistoricConventionWithoutUsingTodaysInventory() {
        val source = seed()
        val load = SetCorrection.load(source, "57,125")
        val seconds = SetCorrection.seconds(load, "64")
        val rest = SetCorrection.rest(seconds, "83")
        val draft = SetCorrection.rpe(rest, "7,255")
        val result = requireNotNull(SetCorrection.prepare(source, draft))
        assertEquals(actual.copy(load = actual.load.copy(kg = 57.125), seconds = 64, realRest = 83, rpe = 7.255), result)
        assertEquals(actual.id, result.id); assertEquals(actual.at, result.at); assertEquals(actual.step, result.step)
        assertEquals(actual.ordinal, result.ordinal); assertEquals(actual.perSide, result.perSide)
        assertEquals(20.0, result.load.tare!!, 0.0); assertEquals(actual.load.equipment, result.load.equipment)
        assertNull(actual.seconds); assertNull(actual.realRest); assertEquals(8.0, actual.rpe!!, 0.0)
        assertEquals(90, source.targetSeconds); assertEquals(120, step.rest)
    }

    @Test fun emptyInvalidOrIncompleteInputNeverBecomesZeroOrAClampedValidFact() {
        val source = seed()
        for (text in listOf("", "-1", "7,", "NaN", "Infinity", "1e2", "abc")) {
            val draft = SetCorrection.load(source, text)
            assertNull(text, draft.load.kg); assertNotNull(text, draft.blockerFr)
            assertNull(text, SetCorrection.prepare(source, draft))
        }
        for (text in listOf("", "-1", "0", "1,5", "2147483648", "90 s")) {
            val draft = SetCorrection.seconds(source, text)
            assertNotNull(text, draft.blockerFr); assertNull(text, SetCorrection.prepare(source, draft))
        }
        for (text in listOf("", "-1", "1,5", "2147483648", "90 s")) {
            val draft = SetCorrection.rest(source, text)
            assertNotNull(text, draft.blockerFr); assertNull(text, SetCorrection.prepare(source, draft))
            assertNotEquals(0, draft.realRest)
        }
        for (text in listOf("", "-1", "11", "7,", "NaN", "Infinity", "inconnu")) {
            val draft = SetCorrection.rpe(source, text)
            assertNotNull(text, draft.blockerFr); assertNull(text, SetCorrection.prepare(source, draft))
        }
        assertNull(source.seconds); assertNull(source.realRest)
        val explicitZeroRest = SetCorrection.rest(source, "0")
        assertEquals(0, requireNotNull(SetCorrection.prepare(source, explicitZeroRest)).realRest)
        assertNull(SetCorrection.prepare(source.copy(originAt = null), source.copy(originAt = null)))
    }

    @Test fun absentDimensionsStayUnknownAndOnlyExplicitRemovalCanDropAKnownMeasure() {
        val source = seed()
        val changedLoad = SetCorrection.load(source, "57,5")
        val onlyLoad = requireNotNull(SetCorrection.prepare(source, changedLoad))
        assertNull(onlyLoad.seconds); assertNull(onlyLoad.distanceM); assertNull(onlyLoad.realRest)
        assertEquals(8.0, onlyLoad.rpe!!, 0.0); assertNull(onlyLoad.rir)
        val known = source.copy(seconds = 64, realRest = 83)
        assertNull(SetCorrection.prepare(known, SetCorrection.seconds(known, "")))
        assertNull(SetCorrection.prepare(known, SetCorrection.rest(known, "")))
        val explicitUnknown = requireNotNull(SetCorrection.prepare(known, known.copy(seconds = null, realRest = null)))
        assertNull(explicitUnknown.seconds); assertNull(explicitUnknown.realRest); assertEquals(actual.reps, explicitUnknown.reps)
        val timeOnly = source.copy(reps = null, seconds = 64)
        assertNull(SetCorrection.prepare(timeOnly, timeOnly.copy(seconds = null)))
    }

    @Test fun changingTheDraftOrSourceRevokesThePreviouslyRenderedSaveWithoutOverwritingTheNewValues() {
        val source = seed()
        val rendered = SetCorrection.load(source, "57,5")
        assertTrue(SetCorrection.isCurrent(source, rendered, source, rendered, false))
        val moreRecentDraft = SetCorrection.rpe(rendered, "7,5")
        assertFalse(SetCorrection.isCurrent(source, rendered, source, moreRecentDraft, false))
        assertFalse(SetCorrection.isCurrent(source, rendered, source.copy(rpe = 7.0), rendered, false))
        assertFalse(SetCorrection.isCurrent(source, rendered, source, rendered, true))
        assertFalse(SetCorrection.isCurrent(source, rendered, null, rendered, false))
        assertEquals(7.5, moreRecentDraft.rpe!!, 0.0); assertEquals(57.5, moreRecentDraft.load.kg!!, 0.0)
        assertEquals(actual.id, moreRecentDraft.originId); assertEquals(actual.at, moreRecentDraft.originAt)
    }

    @Test fun anExplicitRpeReplacesRirWithoutConversionAndCannotChangeAnyPhysicalUnitOrIdentity() {
        val source = seed().copy(rir = 3, rpe = null, perSide = true)
        val draft = SetCorrection.rpe(source, "7,5")
        assertNull(draft.rir); assertEquals(7.5, draft.rpe!!, 0.0); assertTrue(draft.perSide)
        assertEquals(source.load, draft.load)
        assertNull(SetCorrection.prepare(source, draft.copy(perSide = false)))
        assertNull(SetCorrection.prepare(source, draft.copy(originId = "SYNTHETIC-other")))
        assertNull(SetCorrection.prepare(source, draft.copy(originAt = 9999)))
        assertNull(SetCorrection.prepare(source, draft.copy(ordinal = 2)))
        assertNull(SetCorrection.prepare(source, draft.copy(load = draft.load.copy(tare = 25.0))))
        assertNull(SetCorrection.prepare(source, draft.copy(load = Load(LoadKind.PAIR, 55.5, "SYNTHETIC-pair"))))
        for (load in listOf(Load(LoadKind.BODYWEIGHT), Load(LoadKind.BAND, equipment = "SYNTHETIC-band", band = "rouge"))) {
            val unweighted = source.copy(load = load, targetLoad = load)
            assertEquals(unweighted, SetCorrection.load(unweighted, "60"))
            assertEquals(load, SetCorrection.prepare(unweighted, unweighted.copy(reps = 6))!!.load)
        }
    }

    @Test fun finishedReportReplaysCorrectedFactsExactlyIncludingRestAndPreservesThePartialOutcome() {
        val source = seed()
        val draft = SetCorrection.rpe(SetCorrection.rest(SetCorrection.seconds(SetCorrection.load(source, "57,125"), "64"), "83"), "7,255")
        val result = requireNotNull(SetCorrection.prepare(source, draft))
        val plan = Plan("SYNTHETIC-finished-plan", "Bilan synthétique", "strength", listOf(step))
        val closed = SessionReducer.start("SYNTHETIC-finished", plan, 1000).copy(actual = listOf(actual),
            finished = 2000, stage = Stage.ABORTED)
        val revised = SessionReducer.apply(closed, Action("SYNTHETIC-correct", closed.id, ActionKind.EDIT_RESULT,
            3000, 3000, "SYNTHETIC-boot", result, actual.id))
        assertEquals(closed.finished, revised.finished); assertEquals(closed.stage, revised.stage); assertEquals(closed.plan, revised.plan)
        val report = TrainingReports.of(revised, emptyMap(), DurationView.Unknown("LEGACY_NO_ORIGIN"), ZoneId.of("UTC"))
        val row = report.lines.single().sets.single()
        assertEquals(actual.id, row.resultId); assertTrue(row.corrected)
        assertTrue(row.actualFr.contains("57,125 kg")); assertTrue(row.actualFr.contains("RPE 7,255"))
        assertTrue(row.actualFr.contains("repos réel avant série")); assertTrue(row.actualFr.contains("1 min 23 s"))
        assertTrue(row.actualFr.contains("technique dégradée déclarée")); assertTrue(row.actualFr.contains("allégé volontairement"))
        assertFalse(row.actualFr.contains("57,13 kg")); assertFalse(row.actualFr.contains("RPE 7,26"))
        val activity = SessionReducer.activity(revised, "UTC")
        assertEquals(ActivityState.PARTIAL, activity.state); assertEquals(listOf(result), activity.sets)
        assertEquals(closed.actual.single().at, activity.sets.single().at); assertNull(activity.duration)
        assertEquals(listOf(actual), closed.actual)
    }
}
