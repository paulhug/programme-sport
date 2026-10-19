package com.programmesport.experience.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SportNamesTest {
    @Test fun oneNamePerSportWhateverTheUniverse() {
        assertEquals("Randonnée", SportNames.fr("hike"))
        assertEquals("Marche chargée", SportNames.fr("ruck"))
        assertEquals("Marche", SportNames.fr("walk"))
        assertEquals("Course", SportNames.fr(" RUN "))
        assertEquals("Musculation", SportNames.fr("strength"))
    }

    @Test fun anIdentifierIsNeverShown() {
        listOf(null, "", "kitesurf", "pool").forEach { assertEquals(SportNames.UNKNOWN_FR, SportNames.fr(it)) }
        SportNames.ids.forEach { id ->
            val name = SportNames.fr(id)
            assertFalse("$id affiché brut", name.equals(id, ignoreCase = true) && id != "hyrox" && id != "trail")
            assertTrue(name.first().isUpperCase())
        }
    }
}
