package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SetCorrectionLoadStepsTest {
    private val step = Step("work", "bench", Block.MAIN, 3, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), instruction = "", purpose = "")
    private val actual = SetResult("actual", step.id, step.exercise, step.block, 1, 1234, step.load.copy(kg = 55.5), reps = 7, rpe = 8.0)
    private val seed = SetDraft.correcting(step, actual)

    @Test fun currentPairMachineOrChangedTareCannotSupplyAHistoricalBarTotalButExplicitCorrectionRemainsPossible() {
        for (gear in listOf(Equipment("bar", "Matériel actuel", LoadKind.PAIR, values = listOf(20.0, 100.0), confirmed = true),
            Equipment("bar", "Matériel actuel", LoadKind.MACHINE, values = listOf(20.0, 100.0), confirmed = true),
            Equipment("bar", "Barre actuelle", LoadKind.BAR_TOTAL, values = listOf(25.0, 100.0), tare = 25.0, confirmed = true),
            Equipment("bar", "Barre non confirmée", LoadKind.BAR_TOTAL, values = listOf(20.0, 100.0), tare = 20.0))) {
            assertNull(SetCorrectionLoadSteps.next(seed, listOf(gear), true))
            assertNull(SetCorrectionLoadSteps.next(seed, listOf(gear), false))
            assertNotNull(SetCorrectionLoadSteps.noticeFr(seed, listOf(gear)))
            val explicit = requireNotNull(SetCorrection.prepare(seed, SetCorrection.load(seed, "57,125")))
            assertEquals(actual.copy(load = actual.load.copy(kg = 57.125)), explicit)
            assertEquals(actual.id, explicit.id); assertEquals(actual.at, explicit.at)
            assertEquals(20.0, explicit.load.tare!!, 0.0)
            assertEquals(8.0, explicit.rpe!!, 0.0)
            assertNull(explicit.rir); assertNull(explicit.seconds); assertNull(explicit.realRest)
        }
        assertEquals(55.5, actual.load.kg!!, 0.0)
    }

    @Test fun confirmedSameConventionPreservesDiscretePrecisionAndDoesNotChangeTheOriginalResult() {
        val gear = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, values = listOf(40.0, 55.5, 57.125, 60.0), tare = 20.0, confirmed = true)
        assertNull(SetCorrectionLoadSteps.noticeFr(seed, listOf(gear)))
        val up = requireNotNull(SetCorrectionLoadSteps.next(seed, listOf(gear), true))
        assertEquals(57.125, up, 0.0)
        assertEquals(40.0, SetCorrectionLoadSteps.next(seed, listOf(gear), false)!!, 0.0)
        val corrected = requireNotNull(SetCorrection.prepare(seed, seed.withLoad(up)))
        assertEquals(actual.copy(load = actual.load.copy(kg = 57.125)), corrected)
        assertEquals(55.5, actual.load.kg!!, 0.0)
        assertNull(SetCorrectionLoadSteps.next(SetDraft.seed(step, 1, null), listOf(gear), true))
    }
}
