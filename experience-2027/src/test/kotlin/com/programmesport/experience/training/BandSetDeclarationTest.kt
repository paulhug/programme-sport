package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class BandSetDeclarationTest {
    private val unknown = Step("work", "band_row", Block.MAIN, 2, reps = 8, rest = 60,
        load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "band"), instruction = "", purpose = "", perSide = true)
    private val gear = Equipment("band", "Élastiques", LoadKind.BAND, bands = listOf("léger", "fort"), confirmed = true)

    @Test fun confirmedBandConventionDoesNotSelectABandOrInventKilograms() {
        val draft = SetDraft.seed(unknown, 1, null).resolveEquipment(listOf(gear))
        assertEquals(LoadKind.BAND, draft.load.kind)
        assertNull(draft.load.band)
        assertNull(draft.load.kg)
        assertNull(draft.build("actual", 1200))
        assertEquals(unknown.load, draft.targetLoad)
    }

    @Test fun unknownOrUnconfirmedEquipmentCannotBecomeAMeasuredBand() {
        for (inventory in listOf(emptyList(), listOf(gear.copy(confirmed = false)), listOf(gear.copy(kind = LoadKind.EQUIPMENT_UNKNOWN)))) {
            val draft = SetDraft.seed(unknown, 1, null).resolveEquipment(inventory)
            assertEquals(unknown.load, draft.load)
            assertNull(draft.build("r", 1200))
        }
    }

    @Test fun explicitBandKeepsSideUnknownFeelingsAndTheUnchangedCalibrationTarget() {
        val prepared = SetDraft.seed(unknown, 1, null).resolveEquipment(listOf(gear))
        val chosen = prepared.withBand("  léger  ")
        val actual = requireNotNull(chosen.build("actual", 1200))
        assertEquals("léger", actual.load.band)
        assertEquals("band", actual.load.equipment)
        assertEquals(LoadKind.BAND, actual.load.kind)
        assertTrue(actual.perSide)
        assertNull(actual.load.kg); assertNull(actual.load.tare)
        assertNull(actual.rpe); assertNull(actual.rir); assertNull(actual.realRest)
        assertNull(TrainingReports.loadVolume(actual))
        assertEquals(unknown.load, chosen.targetLoad)
        assertFalse(chosen.matchesTarget)
        assertTrue(chosen.summaryFr.contains("léger"))
        assertTrue(chosen.summaryFr.contains("par côté"))
        val reopened = Codec.json.decodeFromString(SetResult.serializer(), Codec.json.encodeToString(SetResult.serializer(), actual))
        assertEquals(actual, reopened)
        assertNull(SetResultPhrase.preview(chosen, "8 à 60 kg"))
        assertNull(prepared.build("none", 1200))
    }

    @Test fun changingBandNeverConvertsOrRewritesThePrescriptionAndClearingBlocksValidation() {
        val target = unknown.copy(load = Load(LoadKind.BAND, equipment = "band", band = "fort"))
        val prepared = SetDraft.seed(target, 1, null)
        assertTrue(prepared.matchesTarget)
        val light = prepared.withBand("léger")
        assertFalse(light.matchesTarget)
        assertEquals(target.load, light.targetLoad)
        assertEquals("fort", prepared.load.band)
        assertNull(light.withBand("").build("r", 1200))
        assertNull(light.withBand("a".repeat(161)).build("r", 1200))
        assertNull(light.withBand("léger\nfort").build("r", 1200))
        val pair = SetDraft.seed(unknown.copy(load = Load(LoadKind.PAIR, 12.125, "pair")), 1, null)
        assertEquals(pair, pair.withBand("léger"))
        assertFalse(pair.copy(load = pair.load.copy(kind = LoadKind.OBJECT)).matchesTarget)
    }

    @Test fun completedReportKeepsTheActualBandSeparateFromTheTargetAndDoesNotCreateTonnage() {
        val target = unknown.copy(load = Load(LoadKind.BAND, equipment = "band", band = "fort"))
        val actual = requireNotNull(SetDraft.seed(target, 1, null).withBand("léger").build("actual", 1200))
        val source = Session("session", Plan("plan", "Élastique", "strength", listOf(target)), 1000, null,
            stage = Stage.ABORTED, actual = listOf(actual), finished = 2000)
        val report = TrainingReports.of(source, emptyMap(), DurationView.Unknown("origine inconnue"), java.time.ZoneId.of("Europe/Paris"))
        val line = report.lines.single()
        assertTrue(line.plannedFr.contains("fort"))
        assertTrue(line.sets.single().actualFr.contains("léger"))
        assertNull(report.totals.loadVolumeKg)
        assertNull(actual.load.kg)
    }

    @Test fun historicalBandCorrectionPreservesIdentityAndRejectsAnotherEquipmentOrConvention() {
        val target = unknown.copy(load = Load(LoadKind.BAND, equipment = "band", band = "fort"))
        val actual = requireNotNull(SetDraft.seed(target, 1, null).build("actual", 1200))
        val original = SetDraft.correcting(target, actual)
        val draft = original.withBand("léger")
        val revised = requireNotNull(SetCorrection.prepare(original, draft))
        assertEquals(actual.copy(load = actual.load.copy(band = "léger")), revised)
        assertEquals(actual.id, revised.id); assertEquals(actual.at, revised.at)
        assertEquals(target.load, draft.targetLoad)
        assertNull(SetCorrection.prepare(original, draft.copy(load = draft.load.copy(equipment = "new-band"))))
        assertNull(SetCorrection.prepare(original, draft.copy(load = draft.load.copy(tare = 20.0))))
        assertNull(SetCorrection.prepare(original, draft.withBand("")))
        assertEquals("fort", actual.load.band)
    }
}
