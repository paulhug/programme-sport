package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class BandResultCorrectionTest {
    private val step = Step("work", "low_row", Block.MAIN, 2, reps = 8, rest = 60,
        load = Load(LoadKind.BAND, equipment = "bands", band = "fort"), instruction = "", purpose = "", perSide = true)
    private val actual = SetResult("actual", step.id, step.exercise, step.block, 1, 1200, step.load,
        reps = 7, rir = 3, realRest = 85, perSide = true)
    private fun session() = Session("session", Plan("plan", "Source", "strength", listOf(step)), 1000, step.id,
        stage = Stage.REST, actual = listOf(actual), timer = Timer(1200, 200, "boot", 60, 45))
    private fun correct(source: Session, result: SetResult) = SessionReducer.apply(source,
        Action("correct", source.id, ActionKind.EDIT_RESULT, 1500, 500, "boot", result, actual.id))

    @Test fun explicitlyCorrectingTheActualBandKeepsItsIdentityRestAndTargetAndReplaysOnce() {
        val source = session()
        val revised = actual.copy(load = actual.load.copy(band = "léger"))
        val after = correct(source, revised)
        assertEquals(listOf(revised), after.actual)
        assertEquals(source.plan, after.plan)
        assertEquals(source.timer, after.timer)
        assertEquals(source.current, after.current)
        assertEquals(source.stage, after.stage)
        assertEquals(source.done, after.done)
        assertEquals(actual.at, revised.at)
        assertEquals(1, after.corrections.size)
        assertEquals(after, correct(after, revised))
        val closed = source.copy(stage = Stage.ABORTED, finished = 1400, timer = null)
        val corrected = correct(closed, revised)
        assertEquals(closed.finished, corrected.finished)
        assertEquals(Stage.ABORTED, corrected.stage)
        assertEquals(listOf(revised), SessionReducer.activity(corrected, "Europe/Paris").sets)
    }

    @Test fun changingBandDoesNotAuthorizeChangingEquipmentUnitsTareSideOrAnyIdentity() {
        val source = session()
        for (changed in listOf(actual.copy(load = actual.load.copy(equipment = "different", band = "léger")),
            actual.copy(load = Load(LoadKind.PAIR, 12.5, "bands")),
            actual.copy(load = actual.load.copy(tare = 20.0, band = "léger")),
            actual.copy(load = actual.load.copy(kg = 12.5, band = "léger")),
            actual.copy(load = actual.load.copy(band = "")), actual.copy(perSide = false),
            actual.copy(at = 1300), actual.copy(step = "other"))) {
            assertThrows(IllegalArgumentException::class.java) { correct(source, changed) }
            assertEquals(listOf(actual), source.actual)
            assertEquals("fort", source.plan.steps.single().load.band)
        }
    }

    @Test fun ordinaryKilogramCorrectionStillConservesTheExactConvention() {
        val pair = actual.copy(load = Load(LoadKind.PAIR, 12.125, "pair"))
        val source = session().copy(actual = listOf(pair))
        val revised = pair.copy(load = pair.load.copy(kg = 10.0625))
        assertEquals(revised, correct(source, revised).actual.single())
        assertThrows(IllegalArgumentException::class.java) { correct(source, revised.copy(load = revised.load.copy(kind = LoadKind.OBJECT))) }
    }
}
