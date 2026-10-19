package com.programmesport.experience.outdoor

import com.programmesport.experience.journal.ActivityDurations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroundNatureTest {
    @Test fun aDominantNatureIsSaidWithItsLengthAndTheRestFollows() {
        val lines = GroundNature.linesFr(GroundShares(5100.0, sentierM = 3200.0, cheminM = 1100.0, carriageM = 800.0))
        assertEquals(listOf("Surtout sentier : 3,2 km sur 5,1 km renseignés.", "Aussi : chemin 1,1 km · route 800 m", GroundNature.CAUTION_FR), lines)
    }

    @Test fun mixedWaysAreNotPresentedAsATrail() {
        val lines = GroundNature.linesFr(GroundShares(3000.0, sentierM = 1000.0, cheminM = 900.0, carriageM = 1100.0))
        assertEquals("Voies mêlées sur 3 km renseignés.", lines[0])
        assertTrue(lines[1].startsWith("Route 1,1 km"))
    }

    @Test fun unknownAndRestrictedLengthsAreSaidAndNoInternalInstructionLeaks() {
        val lines = GroundNature.linesFr(GroundShares(5000.0, sentierM = 3000.0, unknownM = 2000.0, restrictedM = 300.0))
        assertTrue(lines.contains("Nature non renseignée sur 2 km ; accès restreint indiqué sur 300 m."))
        lines.forEach { l -> listOf("importance", "seuil", "Ne pas présenter", "%").forEach { assertFalse("$l contient $it", it in l) } }
    }

    @Test fun nothingKnownSaysSo() {
        assertEquals(listOf("Nature des voies non renseignée.", GroundNature.CAUTION_FR), GroundNature.linesFr(GroundShares(2000.0, unknownM = 2000.0)).take(1) + GroundNature.CAUTION_FR)
    }

    @Test fun durationsNeverShowRawSeconds() {
        val l = ActivityDurations.lines(4320, 3720, ActivityDurations.Case.PAUSES_MEASURED_CONTINUOUS_SPORT)
        assertEquals("Durée totale", l.totalLabelFr); assertEquals("1 h 12", l.totalFr); assertEquals("du départ à l'arrêt, pauses comprises", l.totalNoteFr)
        assertEquals("1 h 02", l.activeFr)
        assertTrue(l.activeNoteFr!!.contains("pas une course continue"))
        val plain = ActivityDurations.lines(3120, null, ActivityDurations.Case.UNDOCUMENTED)
        assertEquals("Durée", plain.totalLabelFr); assertEquals("52 min", plain.totalFr); assertNull(plain.activeFr); assertNull(plain.totalNoteFr)
        assertEquals("Non mesurée", ActivityDurations.lines(600, null, ActivityDurations.Case.DATA_GAPS).activeFr)
        assertEquals("45 s", ActivityDurations.durationFr(45)); assertEquals("2 h", ActivityDurations.durationFr(7200))
    }
}
