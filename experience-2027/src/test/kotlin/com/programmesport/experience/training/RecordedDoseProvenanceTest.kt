package com.programmesport.experience.training

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class RecordedDoseProvenanceTest {
    private val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0)
    private val step = Step("work", "bench", Block.MAIN, 3, reps = 8, load = load, rest = 90,
        tempo = "3 / 1 / 2", rir = 4, instruction = "Consigne synthétique", purpose = "Travail synthétique")
    private fun result() = SetResult("actual", step.id, step.exercise, step.block, 1, 1000,
        load.copy(kg = 55.0), reps = 7, seconds = 30, distanceM = 10.0,
        rir = 1, realRest = 85, techniqueOk = false)

    @Test fun onlyTheImmediatelyPreviousComparableSetCanPrefillTheLoadAndItsOtherFactsNeverCarryForward() {
        val previous = result()
        val draft = SetDraft.seed(step, 2, previous)
        assertEquals(previous.load, draft.load)
        assertTrue(draft.loadFromPrevious)
        val recorded = requireNotNull(draft.build("next", 2000))
        assertEquals(step.reps, recorded.reps)
        assertNull(recorded.seconds)
        assertNull(recorded.distanceM)
        assertNull(recorded.rir)
        assertNull(recorded.rpe)
        assertNull(recorded.techniqueOk)
        assertNull(recorded.realRest)
        for (other in listOf(previous.copy(step = "other"), previous.copy(exercise = "squat"),
            previous.copy(block = Block.WARMUP), previous.copy(ordinal = 2), previous.copy(perSide = true),
            previous.copy(load = previous.load.copy(tare = 15.0)), previous.copy(rir = 11))) {
            val isolated = SetDraft.seed(step, 2, other)
            assertEquals(step.load, isolated.load)
            assertFalse(isolated.loadFromPrevious)
        }
    }

    @Test fun aCataloguedButUnconfirmedBarMassNeverBecomesAMeasuredTare() {
        val unknown = step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar"))
        val catalogue = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, tare = 20.0)
        val unconfirmed = SetDraft.seed(unknown, 1, null).resolveEquipment(listOf(catalogue))
        assertEquals(LoadKind.ADDED_UNKNOWN_TARE, unconfirmed.load.kind)
        assertNull(unconfirmed.load.tare)
        assertNull(unconfirmed.load.kg)
        assertNull(unconfirmed.build("actual", 1000))
        val declared = requireNotNull(unconfirmed.withLoad(12.5).build("actual", 1000))
        assertEquals(12.5, declared.load.kg!!, 0.0)
        assertEquals(LoadKind.ADDED_UNKNOWN_TARE, declared.load.kind)
        val confirmed = catalogue.copy(confirmed = true, values = listOf(20.0, 40.0, 55.0, 60.0))
        val known = SetDraft.seed(unknown, 1, null).resolveEquipment(listOf(confirmed))
        assertEquals(LoadKind.BAR_TOTAL, known.load.kind)
        assertEquals(20.0, known.load.tare!!, 0.0)
        assertNull(known.load.kg)
    }

    @Test fun aReopenedPreviousLoadIsResetToUnknownWhenItsPhysicalConventionChanges() {
        val unknown = step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar"))
        val previous = result()
        val confirmed = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, tare = 20.0, confirmed = true)
        val restored = Codec.json.decodeFromString(SetResult.serializer(), Codec.json.encodeToString(SetResult.serializer(), previous))
        val same = SetDraft.seed(unknown, 2, restored).resolveEquipment(listOf(confirmed))
        assertEquals(previous.load, same.load)
        val changed = SetDraft.seed(unknown, 2, restored).resolveEquipment(listOf(confirmed.copy(tare = 25.0)))
        assertEquals(25.0, changed.load.tare!!, 0.0)
        assertNull(changed.load.kg)
        assertFalse(changed.loadFromPrevious)
        assertNull(changed.build("new", 2000))
        val removed = SetDraft.seed(unknown, 2, restored).resolveEquipment(emptyList())
        assertEquals(unknown.load, removed.load)
        assertNull(removed.build("new", 2000))
    }

    @Test fun rapidEntryKeepsBarPairSideAndAddedWeightUnitsAndRejectsAnInvalidBarTotal() {
        val pair = step.copy(load = Load(LoadKind.PAIR, 20.0, "pair"), perSide = true)
        val pairPreview = requireNotNull(SetResultPhrase.preview(SetDraft.seed(pair, 1, null), "7 à 12,5 kg"))
        val pairResult = requireNotNull(pairPreview.build("pair", 1000))
        assertEquals(LoadKind.PAIR, pairResult.load.kind)
        assertEquals(12.5, pairResult.load.kg!!, 0.0)
        assertTrue(pairResult.perSide)
        assertEquals(350.0, TrainingReports.loadVolume(pairResult)!!, 0.0)
        assertNull(SetResultPhrase.preview(SetDraft.seed(step, 1, null), "8 à 10 kg"))
        val bar = requireNotNull(SetResultPhrase.preview(SetDraft.seed(step, 1, null), "7 à 55,5"))
        assertEquals(LoadKind.BAR_TOTAL, bar.load.kind)
        assertEquals(20.0, bar.load.tare!!, 0.0)
        for (kind in listOf(LoadKind.BODYWEIGHT_PLUS, LoadKind.ADDED_UNKNOWN_TARE)) {
            val added = step.copy(load = Load(kind, 5.0, "added"))
            val preview = requireNotNull(SetResultPhrase.preview(SetDraft.seed(added, 1, null), "7 à 12,5"))
            assertEquals(kind, preview.load.kind)
            assertEquals(12.5, preview.load.kg!!, 0.0)
            assertNull(TrainingReports.loadVolume(requireNotNull(preview.build("added", 1000))))
        }
    }

    @Test fun reportDoesNotAggregateDifferentConventionsAndWarmupIsNotCountedAsWorkVolume() {
        val pairStep = step.copy(id = "pair", exercise = "pair-exercise", load = Load(LoadKind.PAIR, 20.0, "pair"))
        val warm = step.copy(id = "warm", block = Block.WARMUP)
        val plan = Plan("synthetic", "Synthétique", "strength", listOf(warm, step, pairStep))
        val bar = result().copy(reps = 8, seconds = null, distanceM = null)
        val pair = bar.copy(id = "pair-result", step = pairStep.id, exercise = pairStep.exercise, load = pairStep.load)
        val preparation = bar.copy(id = "warm-result", step = warm.id, block = Block.WARMUP, load = load.copy(kg = 100.0))
        val session = SessionReducer.start("synthetic", plan, 1000).copy(stage = Stage.ABORTED, finished = 2000,
            actual = listOf(preparation, bar, pair))
        val mixed = TrainingReports.of(session, emptyMap(), DurationView.Elapsed(1000), ZoneId.of("UTC"))
        assertNull(mixed.totals.loadVolumeKg)
        assertTrue(mixed.totals.volumeNoteFr!!.contains("conventions"))
        val onlyBar = TrainingReports.of(session.copy(actual = listOf(preparation, bar)), emptyMap(), DurationView.Elapsed(1000), ZoneId.of("UTC"))
        assertEquals(440.0, onlyBar.totals.loadVolumeKg!!, 0.0)
        assertEquals(2, onlyBar.totals.setsDone)
        assertNull(TrainingReports.loadVolume(bar.copy(load = Load(LoadKind.OBJECT, Double.MAX_VALUE, "object"))))
        assertNull(TrainingReports.loadVolume(bar.copy(rpe = Double.NaN)))
    }

    @Test fun correctingAKnownDoseDoesNotRequireInventingAnotherDimensionFromItsPrescription() {
        val swimming = step.copy(exercise = "swim_freestyle", reps = null, seconds = 120,
            load = Load(LoadKind.BODYWEIGHT))
        val distanceOnly = SetResult("known-distance", swimming.id, swimming.exercise, swimming.block, 1, 1000,
            swimming.load, distanceM = 75.5, rpe = 7.5)
        val corrected = requireNotNull(SetDraft.correcting(swimming, distanceOnly).withDistance(100.25).build("ignored", 2000))
        assertEquals(distanceOnly.id, corrected.id)
        assertEquals(distanceOnly.at, corrected.at)
        assertEquals(distanceOnly.load, corrected.load)
        assertEquals(100.25, corrected.distanceM!!, 0.0)
        assertNull(corrected.seconds)
        assertNull(corrected.reps)
        assertEquals(7.5, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
        assertNull(SetDraft.correcting(swimming, distanceOnly).copy(distanceM = null).build("ignored", 2000))
        assertNotNull(SetDraft.correcting(swimming, distanceOnly).copy(distanceM = null).blockerFr)
    }
}
