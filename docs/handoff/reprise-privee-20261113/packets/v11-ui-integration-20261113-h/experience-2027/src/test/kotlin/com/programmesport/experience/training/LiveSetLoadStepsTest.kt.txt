package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class LiveSetLoadStepsTest {
    private val at = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "bench", Block.MAIN, 3, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, 55.5, "bar", 20.0), instruction = "", purpose = "")
    private val draft = SetDraft.seed(step, 1, null).withRpe(7.5)
    private val gear = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, values = listOf(20.0, 55.5, 57.125, 60.375), tare = 20.0, confirmed = true)

    @Test fun aSharedIdCannotBorrowAnotherKindTareOrUnconfirmedInventoryButExplicitActualEntryRemainsAvailable() {
        val changed = listOf(gear.copy(kind = LoadKind.PAIR, tare = null), gear.copy(kind = LoadKind.MACHINE, tare = null),
            gear.copy(tare = 25.0), gear.copy(confirmed = false), gear.copy(values = listOf(Double.NaN)))
        for (current in changed) {
            assertNull(current.toString(), LiveSetLoadSteps.next(draft, listOf(current), true))
            assertNull(current.toString(), LiveSetLoadSteps.next(draft, listOf(current), false))
            assertNotNull(LiveSetLoadSteps.noticeFr(draft, listOf(current)))
            val entered = SetLoadEntry.apply(draft, "56,0625")
            val actual = requireNotNull(entered.build("actual", at.wall))
            assertEquals(draft.load.copy(kg = 56.0625), actual.load)
            assertEquals(7.5, actual.rpe!!, 0.0)
            assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.realRest)
            val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), at.wall, at)
            val saved = SessionReducer.apply(source, Action("validate", source.id, ActionKind.VALIDATE, at.wall, at.mono, at.boot, actual))
            assertEquals(listOf(actual), saved.actual)
            assertEquals(source.plan, saved.plan)
        }
    }

    @Test fun anAbsentOrAmbiguousEquipmentDoesNotBecomeGenericGuessedStockOrUseAnotherObject() {
        for (inventory in listOf(emptyList(), listOf(gear.copy(id = "other")), listOf(gear, gear.copy(name = "Autre barre")))) {
            assertNull(LiveSetLoadSteps.next(draft, inventory, true))
            assertNull(LiveSetLoadSteps.next(draft, inventory, false))
            assertNotNull(LiveSetLoadSteps.noticeFr(draft, inventory))
        }
        assertEquals(55.5, draft.load.kg!!, 0.0)
    }

    @Test fun matchingConfirmedDiscreteStockKeepsExactDecimalsAndPerHandOrBarConventions() {
        val increased = requireNotNull(LiveSetLoadSteps.prepare(draft, listOf(gear), listOf(gear), true))
        assertEquals(step.load.copy(kg = 57.125), increased.load)
        assertEquals(step.load, increased.targetLoad)
        assertEquals(7.5, increased.rpe!!, 0.0)
        val pair = SetDraft.seed(step.copy(perSide = true, load = Load(LoadKind.PAIR, 55.5, "pair")), 1, null)
        val pairGear = gear.copy(id = "pair", kind = LoadKind.PAIR, tare = null)
        val nextPair = requireNotNull(LiveSetLoadSteps.prepare(pair, listOf(pairGear), listOf(pairGear), true))
        assertTrue(nextPair.perSide)
        assertEquals(pair.load.copy(kg = 57.125), nextPair.load)
        assertNull(nextPair.load.tare)
        assertEquals(55.5, pair.load.kg!!, 0.0)
    }

    @Test fun anOldControlCannotUseEvenPreviouslyCompatibleStockAfterItChangesWithoutASessionEdit() {
        val shown = listOf(gear)
        for (current in listOf(listOf(gear.copy(values = listOf(20.0, 55.5, 58.0625))), listOf(gear.copy(confirmed = false)),
            listOf(gear.copy(kind = LoadKind.PAIR, tare = null)))) {
            assertNull(LiveSetLoadSteps.prepare(draft, shown, current, true))
            assertNull(LiveSetLoadSteps.prepare(draft, shown, current, false))
        }
        val fresh = listOf(gear.copy(values = listOf(20.0, 55.5, 58.0625)))
        assertEquals(58.0625, requireNotNull(LiveSetLoadSteps.prepare(draft, fresh, fresh, true)).load.kg!!, 0.0)
        assertEquals(55.5, draft.load.kg!!, 0.0)
    }

    @Test fun missingKilogramsNeedCompatibleConfirmedStockWhileBandsAndUnknownConventionsNeverBecomeKilograms() {
        val unknownKg = draft.copy(load = draft.load.copy(kg = null))
        assertEquals(20.0, LiveSetLoadSteps.next(unknownKg, listOf(gear), true)!!, 0.0)
        assertNull(LiveSetLoadSteps.next(unknownKg, listOf(gear.copy(kind = LoadKind.PAIR, tare = null)), true))
        assertNull(LiveSetLoadSteps.next(unknownKg, emptyList(), true))
        assertNull(unknownKg.load.kg)
        for (kind in listOf(LoadKind.BAND, LoadKind.BODYWEIGHT, LoadKind.EQUIPMENT_UNKNOWN)) {
            val unquantified = SetDraft.seed(step.copy(load = Load(kind, equipment = "bar", band = "rouge".takeIf { kind == LoadKind.BAND })), 1, null)
            assertNull(LiveSetLoadSteps.next(unquantified, listOf(gear), true))
            assertNull(LiveSetLoadSteps.next(unquantified, listOf(gear), false))
            assertNull(unquantified.load.kg)
            if (kind == LoadKind.BAND) {
                val explicit = unquantified.withBand("bleu réellement utilisé")
                assertEquals("bleu réellement utilisé", requireNotNull(explicit.build("band", at.wall)).load.band)
                assertEquals(LoadKind.BAND, explicit.load.kind)
                assertNull(explicit.load.kg)
            }
        }
    }
}
