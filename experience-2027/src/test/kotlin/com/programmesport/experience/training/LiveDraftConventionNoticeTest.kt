package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** The retained human declaration and the currently edited inventory remain different facts. */
class LiveDraftConventionNoticeTest {
    private val bar = Equipment("bar", "Barre", LoadKind.BAR_TOTAL, listOf(20.125, 50.125), tare = 20.125, confirmed = true)
    private val step = Step("work", "bench", Block.MAIN, 2, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, equipment = "bar", tare = 20.125), instruction = "", purpose = "")
    private fun entered() = requireNotNull(SetResultPhrase.preview(SetDraft.seed(step, 1, null),
        "6 à 50,125 kg, RPE 7,5, repos 90 s"))

    @Test fun changedTareOrRemovedStockExplainsTheExactTareStillBeingDeclaredWithoutChangingTheHumanMeasurement() {
        val draft = entered()
        for (inventory in listOf(emptyList(), listOf(bar.copy(tare = 25.125, values = listOf(25.125, 75.0625))),
            listOf(bar.copy(kind = LoadKind.PAIR, tare = null)), listOf(bar.copy(confirmed = false)))) {
            val notice = requireNotNull(LiveSetLoadSteps.noticeFr(draft, inventory))
            assertTrue(notice, notice.contains("Tare conservée pour cette déclaration : 20,125 kg"))
            assertFalse(notice.contains("25,125 kg"))
            assertNull(LiveSetLoadSteps.next(draft, inventory, true))
            val actual = requireNotNull(draft.build("actual", 1800000000000))
            assertEquals(Load(LoadKind.BAR_TOTAL, 50.125, "bar", 20.125), actual.load)
            assertEquals(6, actual.reps); assertEquals(7.5, actual.rpe!!, 0.0); assertEquals(90, actual.realRest)
            assertNull(actual.seconds); assertNull(actual.rir)
        }
        assertNull(LiveSetLoadSteps.noticeFr(draft, listOf(bar)))
    }

    @Test fun aPairNeverAcquiresTheCurrentBarTareOrATotalAndAnUnknownConventionNeverGetsATareClaim() {
        val pair = entered().copy(load = Load(LoadKind.PAIR, 12.0625, "bar"), perSide = true)
        val notice = requireNotNull(LiveSetLoadSteps.noticeFr(pair, listOf(bar)))
        assertFalse(notice.contains("Tare conservée"))
        val actual = requireNotNull(pair.build("pair", 1800000000000))
        assertEquals(pair.load, actual.load); assertNull(actual.load.tare); assertTrue(actual.perSide)
        val unknown = SetDraft.seed(step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar")), 1, null)
        assertFalse(requireNotNull(LiveSetLoadSteps.noticeFr(unknown, listOf(bar))).contains("Tare conservée"))
        assertNull(unknown.build("unknown", 1800000000000))
        assertNull(unknown.load.kg); assertNull(unknown.load.tare)
    }
}
