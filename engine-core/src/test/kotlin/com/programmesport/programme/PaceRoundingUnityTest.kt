package com.programmesport.programme

import com.programmesport.pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit bêta, suspicion G : une seule règle d'arrondi d'allure, celle du reste de l'appli. */
class PaceRoundingUnityTest {
    @Test fun programmeSheetRoundsLikeTheRestOfTheApp() {
        assertEquals("6:00/km", pace(359.7))
        assertEquals("5:59/km", pace(359.4))
        val line = ProgramSheet.lineFr(ProgramSheet.Goal(ProgramSheet.Kind.PACE, "Allure 10 km", start = 359.7, targets = listOf(359.7)))
        assertTrue(line, "6:00/km" in line && "5:59/km" !in line)
    }
}
