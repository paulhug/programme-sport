package com.programmesport.osmdata

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

/** Lectures provisoires des horaires, du revêtement et de la difficulté (en attendant les moteurs de Mistral). */
class OsmFactsTest {
    private val paris = ZoneId.of("Europe/Paris")
    // 2026-11-20 est un vendredi.
    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 11, day, h, m, 0, 0, paris)
    private val checker = OpeningHoursChecker.DEFAULT

    @Test fun twentyFourSevenIsAlwaysOpen() {
        assertEquals(true, checker.isOpen("24/7", at(20, 3)))
    }

    @Test fun aDayRangeAndATimeRangeAreRead() {
        val h = "Mo-Fr 08:00-18:00; Sa 09:00-12:00"
        assertEquals(true, checker.isOpen(h, at(20, 9)))      // vendredi 9 h
        assertEquals(false, checker.isOpen(h, at(20, 18)))    // la fin est exclue
        assertEquals(false, checker.isOpen(h, at(20, 7, 59)))
        assertEquals(true, checker.isOpen(h, at(21, 10)))     // samedi
        assertEquals(false, checker.isOpen(h, at(21, 13)))
        assertEquals(false, checker.isOpen(h, at(22, 10)))    // dimanche : aucune règle, fermé
    }

    @Test fun twoSlotsAndOffAreRead() {
        val h = "Mo-Su 08:00-12:00,14:00-19:00; We off"
        assertEquals(true, checker.isOpen(h, at(20, 15)))
        assertEquals(false, checker.isOpen(h, at(20, 13)))
        assertEquals(false, checker.isOpen(h, at(18, 10)))    // mercredi 18/11 : « off » remplace la règle générale
    }

    @Test fun anOvernightSlotRunsIntoTheNextMorning() {
        val h = "Fr-Sa 22:00-02:00"
        assertEquals(true, checker.isOpen(h, at(20, 23)))     // vendredi soir
        assertEquals(true, checker.isOpen(h, at(21, 1)))      // samedi 1 h : suite du créneau de vendredi
        assertEquals(false, checker.isOpen(h, at(21, 3)))
        assertEquals(true, checker.isOpen(h, at(22, 1)))      // dimanche 1 h : suite du créneau de samedi
        assertEquals(false, checker.isOpen(h, at(22, 23)))    // dimanche soir : pas de règle
    }

    @Test fun whatIsNotReadableIsNullNeverOpen() {
        for (h in listOf("", "sunrise-sunset", "Mo-Fr 08:00-18:00; PH off", "Jan-Mar Mo-Fr 08:00-18:00", "sur rendez-vous", "Mo-Xx 08:00-18:00", "08:00-18:00", "Mo 25:99-26:00"))
            assertNull("« $h » ne doit pas être lu", checker.isOpen(h, at(20, 10)))
    }

    @Test fun surfacesAreClassifiedOrLeftUnknown() {
        val c = PathSurfaceClassifier.DEFAULT
        for (s in listOf("gravel", "dirt", "Ground", "grass", "compacted")) assertEquals(s, true, c.unpaved(s))
        for (s in listOf("asphalt", "paved", "concrete", "paving_stones")) assertEquals(s, false, c.unpaved(s))
        for (s in listOf(null, "", "  ", "bitumen_ish")) assertNull(s, c.unpaved(s))
    }

    @Test fun sacScaleGetsAFrenchLabelOrNull() {
        val d = HikingDifficulty.DEFAULT
        assertTrue(d.labelFr("hiking")!!.contains("T1"))
        assertTrue(d.labelFr("demanding_mountain_hiking")!!.contains("T3"))
        assertNull(d.labelFr(null)); assertNull(d.labelFr("très dur"))
    }
}
