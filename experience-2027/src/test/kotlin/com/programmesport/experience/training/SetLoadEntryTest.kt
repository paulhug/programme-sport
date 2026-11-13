package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SetLoadEntryTest {
    private val at = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "bench", Block.MAIN, 3, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), instruction = "", purpose = "")
    private fun source() = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), at.wall, at)

    @Test fun incompleteOrAmbiguousTextCannotRemainAValidLiveFactAfterInterruption() {
        val source = source()
        val draft = SetDraft.seed(step, 1, null).withRpe(7.5)
        for (text in listOf("55,", "55.", "1e2", "+55", "0x1.0p2", "NaN", "Infinity", "55 kg", "", "1,2,3")) {
            val changed = SetLoadEntry.apply(draft, text)
            assertNull(text, changed.load.kg)
            assertNull(text, changed.build("actual", at.wall + 1000))
            assertEquals(7.5, changed.rpe!!, 0.0)
            assertEquals(draft.load.copy(kg = null), changed.load)
            assertNull(changed.rir); assertNull(changed.realRest)
        }
        assertTrue(source.actual.isEmpty())
        assertEquals(60.0, draft.targetLoad.kg!!, 0.0)
    }

    @Test fun explicitDecimalFlowsThroughTheRealResultReducerReportAndRoundTripWithoutChangingTheConvention() {
        val draft = SetLoadEntry.apply(SetDraft.seed(step, 1, null).withRpe(7.5), "55,125")
        val actual = requireNotNull(draft.build("actual", at.wall + 1000))
        val saved = SessionReducer.apply(source(), Action("validate", "source", ActionKind.VALIDATE,
            at.wall + 1000, at.mono + 1000, at.boot, actual))
        assertEquals(listOf(actual), saved.actual)
        assertEquals(step.load.copy(kg = 55.125), actual.load)
        assertEquals(7.5, actual.rpe!!, 0.0)
        assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.realRest); assertNull(actual.distanceM)
        val report = TrainingReports.of(saved, emptyMap(), DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))
        assertTrue(report.lines.single().sets.single().actualFr.contains("55,125 kg"))
        val reopened = Codec.json.decodeFromString(SetResult.serializer(), Codec.json.encodeToString(SetResult.serializer(), actual))
        assertEquals(actual, reopened)
        assertEquals(step.load, saved.plan.steps.single().load)
    }

    @Test fun liveAndHistoricalCorrectionShareStrictInputAndKeepPairSideIdentityAndUnknownDimensions() {
        val pair = step.copy(load = Load(LoadKind.PAIR, 12.125, "pair"), perSide = true)
        val original = requireNotNull(SetDraft.seed(pair, 1, null).withRpe(8.0).build("actual", at.wall + 1000))
        val seed = SetDraft.correcting(pair, original)
        for (text in listOf("11,", "1e2", "11 kg")) {
            assertNull(SetLoadEntry.apply(SetDraft.seed(pair, 2, original), text).build("next", at.wall + 2000))
            assertNull(SetCorrection.prepare(seed, SetCorrection.load(seed, text)))
        }
        val corrected = requireNotNull(SetCorrection.prepare(seed, SetCorrection.rpe(SetCorrection.load(seed, "11,0625"), "7,5")))
        val closed = Session("source", Plan("plan", "Source", "strength", listOf(pair)), at.wall, null,
            stage = Stage.ABORTED, actual = listOf(original), finished = at.wall + 2000)
        val revised = SessionReducer.apply(closed, Action("correct", closed.id, ActionKind.EDIT_RESULT,
            at.wall + 3000, at.mono + 3000, at.boot, corrected, original.id))
        assertEquals(original.copy(load = original.load.copy(kg = 11.0625), rpe = 7.5), revised.actual.single())
        assertEquals(closed.finished, revised.finished)
        assertEquals(Stage.ABORTED, revised.stage)
        assertTrue(corrected.perSide); assertNull(corrected.load.tare)
        assertNull(corrected.rir); assertNull(corrected.seconds); assertNull(corrected.realRest)
    }

    @Test fun emptyInputIsUnknownWhileExplicitZeroAndBandNamesAreNeverReinterpreted() {
        val added = SetDraft.seed(step.copy(load = Load(LoadKind.ADDED_UNKNOWN_TARE, null, "support")), 1, null)
        assertNull(SetLoadEntry.apply(added, "").load.kg)
        assertNull(SetLoadEntry.apply(added, "").build("missing", at.wall))
        val zero = requireNotNull(SetLoadEntry.apply(added, "0").build("zero", at.wall))
        assertEquals(0.0, zero.load.kg!!, 0.0)
        assertEquals(LoadKind.ADDED_UNKNOWN_TARE, zero.load.kind); assertNull(zero.load.tare)
        val band = SetDraft.seed(step.copy(load = Load(LoadKind.BAND, equipment = "band", band = "léger")), 1, null)
        assertEquals(band, SetLoadEntry.apply(band, "55"))
        val body = SetDraft.seed(step.copy(load = Load(LoadKind.BODYWEIGHT)), 1, null)
        assertEquals(body, SetLoadEntry.apply(body, "55"))
        val unknown = SetDraft.seed(step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "unknown")), 1, null)
        assertNull(SetLoadEntry.apply(unknown, "55").build("invalid-unit", at.wall))
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN, SetLoadEntry.apply(unknown, "55").load.kind)
    }
}
