package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class EquipmentRangeTest {
    private val machine =
        Equipment(
            "pulley",
            "Poulie",
            LoadKind.MACHINE,
            confirmed = true,
            minKg = 10.0,
            maxKg = 70.0,
        )

    private fun load(kg: Double) = Load(LoadKind.MACHINE, kg, machine.id)

    @Test
    fun inclusiveBoundsAcceptThePreciseLoadWithoutEnumeratingIncrements() {
        for (kg in listOf(10.0, 52.5, 70.0)) assertTrue(machine.allows(load(kg)))
        for (kg in listOf(9.99, 70.01, Double.NaN, Double.POSITIVE_INFINITY)) assertFalse(
            machine.allows(load(kg))
        )
        assertFalse(machine.copy(confirmed = false).allows(load(52.5)))
        assertFalse(machine.allows(load(52.5).copy(equipment = "other")))
        assertEquals(emptyList<Double>(), machine.values)
    }

    @Test
    fun InvalidOrMixedRangesAreRejected() {
        for (invalid in
            listOf(
                machine.copy(minKg = null),
                machine.copy(maxKg = null),
                machine.copy(minKg = -1.0),
                machine.copy(minKg = 80.0),
                machine.copy(maxKg = Double.POSITIVE_INFINITY),
                machine.copy(kind = LoadKind.BAR_TOTAL),
                machine.copy(values = listOf(10.0, 70.0)),
            )) {
            assertFalse(invalid.valid())
            assertFalse(invalid.allows(load(52.5)))
        }
        assertTrue(machine.copy(minKg = 10.0, maxKg = 10.0).allows(load(10.0)))
    }

    @Test
    fun OldListsKeepTheirMeaningAndNewRangeRoundTrips() {
        val old =
            Codec.json.decodeFromString<Equipment>(
                """{"id":"pulley","name":"Poulie","kind":"MACHINE","values":[10,70],"confirmed":true}"""
            )
        assertFalse(old.hasRange)
        assertFalse(old.allows(load(52.5)))
        assertTrue(old.allows(load(70.0)))
        assertEquals(
            machine,
            Codec.json.decodeFromString<Equipment>(Codec.json.encodeToString(machine)),
        )
        assertEquals(listOf(10.0, 70.0), old.values)
    }

    @Test
    fun AddedLoadRangesPreserveUnknownTareAndNeverBecomeTotals() {
        val added = machine.copy(id = "smith", name = "Smith", kind = LoadKind.ADDED_UNKNOWN_TARE)
        val load = Load(LoadKind.ADDED_UNKNOWN_TARE, 52.5, added.id)
        assertTrue(added.allows(load))
        assertFalse(added.copy(tare = 20.0).allows(load))
        assertFalse(added.allows(Load(LoadKind.BAR_TOTAL, 52.5, added.id, 20.0)))
        assertTrue(added.rangeLabel()!!.contains("ajoutés"))
        assertTrue(load.label().contains("tare inconnue"))
    }

    @Test
    fun BoundsNeverBecomeAutomaticProgressionSteps() {
        val target =
            Step(
                "x",
                "lat_pulldown",
                Block.MAIN,
                2,
                reps = 6,
                load = load(52.5),
                rest = 90,
                rir = 4,
                instruction = "",
                purpose = "",
            )
        val advice =
            Progression.advise(target, emptyList(), machine, 100, false, ContentPack.load().policy)
        assertEquals(target.load, advice.load)
        assertTrue(advice.reason.contains("paliers"))
    }

    @Test
    fun FreeWeightsAcceptInteriorValuesOnlyAfterAnExplicitRangeAndKeepUnits() {
        for (kind in listOf(LoadKind.PAIR, LoadKind.OBJECT, LoadKind.BODYWEIGHT_PLUS)) {
            val old = Equipment("e", "Matériel", kind, values = listOf(2.0, 50.0), confirmed = true)
            val mid = Load(kind, 22.5, old.id)
            assertFalse(old.allows(mid))
            val range = old.copy(values = emptyList(), minKg = 2.0, maxKg = 50.0)
            assertTrue(range.allows(mid))
            assertFalse(range.allows(mid.copy(kg = 50.1)))
            assertEquals(range, Codec.json.decodeFromString<Equipment>(Codec.json.encodeToString(range)))
            assertTrue(range.rangeLabel()!!.contains(when(kind) {
                LoadKind.PAIR -> "par main"
                LoadKind.BODYWEIGHT_PLUS -> "lest"
                else -> "objet"
            }))
        }
    }

    @Test
    fun BarRangesRequireKnownTareAndNeverAcceptAValueBelowTheBar() {
        val bar = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, tare = 20.0, confirmed = true, minKg = 20.0, maxKg = 150.0)
        assertTrue(bar.allows(Load(LoadKind.BAR_TOTAL, 72.5, bar.id, 20.0)))
        assertFalse(bar.allows(Load(LoadKind.BAR_TOTAL, 72.5, bar.id, 15.0)))
        assertFalse(bar.copy(minKg = 2.0).valid())
        assertFalse(bar.copy(tare = null).valid())
        assertFalse(bar.copy(kind = LoadKind.BAND).valid())
        assertFalse(bar.copy(kind = LoadKind.BODYWEIGHT).valid())
    }
}
