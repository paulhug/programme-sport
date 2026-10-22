package com.programmesport.experience.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** P1-8 : trois principaux d'abord, aucun nom perdu, TalkBack entend tout. */
class MuscleFocusViewTest {
    private fun focus(p: List<String>, s: List<String>, coverage: Int = 3, total: Int = 3) = MuscleFocus(p, s, emptyList(), coverage, total, "figure")

    @Test fun threePrimaryFirstThenTheRestOnDemandWithTheirRoles() {
        val v = MuscleFocusView.of(focus(listOf("Quadriceps", "Fessiers", "Mollets", "Ischio-jambiers"), listOf("Abdominaux", "Lombaires")))
        assertEquals(listOf("Quadriceps", "Fessiers", "Mollets"), v.shownFr)
        assertEquals(listOf("Ischio-jambiers"), v.morePrimaryFr)
        assertEquals(listOf("Abdominaux", "Lombaires"), v.secondaryFr)
        assertEquals("+3", v.moreFr)
        assertEquals("Fait travailler surtout : Quadriceps, Fessiers, Mollets, Ischio-jambiers. Aussi : Abdominaux, Lombaires.", v.spokenFr)
    }

    @Test fun aShortListHasNoToggleAndAPartialMapSaysSo() {
        val v = MuscleFocusView.of(focus(listOf("Pectoraux", "Triceps"), emptyList(), coverage = 2, total = 4))
        assertNull(v.moreFr)
        assertEquals("Fait travailler surtout : Pectoraux, Triceps. Carte partielle : 2 exercices sur 4.", v.spokenFr)
    }
}
