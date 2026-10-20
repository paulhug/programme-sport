package com.programmesport.experience.today

import org.junit.Assert.*
import org.junit.Test

class DayActionsAvailabilityTest {
    @Test fun openSessionHasPriorityOverEveryProposalState() {
        for (planned in listOf(null, "Course prévue"))
            for (computing in listOf(false, true))
                assertNull(DayActions.available(planned, live = true, computing = computing))
    }

    @Test fun computationDoesNotPretendThatNothingIsPlanned() {
        assertNull(DayActions.available(null, live = false, computing = true))
        assertNull(DayActions.available("Course prévue", live = false, computing = true))
    }

    @Test fun closedSessionCanChooseOrChangeWithTheSameSheetTitle() {
        val choose = requireNotNull(DayActions.available(null, live = false))
        assertEquals("Choisir une séance", choose.labelFr)
        assertEquals(choose.labelFr, choose.sheetTitleFr)
        assertNull(choose.plannedFr)
        val change = requireNotNull(DayActions.available("Course prévue", live = false))
        assertEquals("Changer ma séance", change.labelFr)
        assertEquals(change.labelFr, change.sheetTitleFr)
        assertEquals("Course prévue", change.plannedFr)
    }
}
