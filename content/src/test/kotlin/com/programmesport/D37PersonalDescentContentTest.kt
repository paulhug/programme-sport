package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class D37PersonalDescentContentTest {
    @Test fun personalTimingProtocolIsExplicitVersionedManualAndContainsItsSafetyAndComparisonLimits() {
        val protocol = ContentPack.load().tests.single { it.id == "descent_segment_personal_v1" }
        assertEquals("d37-personal-descent-v1", protocol.version)
        assertEquals("descent_segment_seconds", protocol.metric); assertEquals("s", protocol.unit)
        assertNull(protocol.guided); assertFalse(protocol.audioRequired)
        for (required in listOf("même segment", "même sens", "temps sec", "bâtons", "personnel facultatif",
            "jamais de niveau ni de percentile", "sentier balisé", "cheville", "genou", "club de trail")) {
            assertTrue(required, protocol.instruction.contains(required))
        }
        assertTrue(protocol.instruction.contains("sans vitesse cible"))
        assertTrue(protocol.warmup.contains("aucune sortie ni aucun volume"))
    }

    @Test fun ownerTechnicalCuesAndNightChecklistHaveNoInventedDoseOrReadinessClaim() {
        assertEquals(5, D37PracticeTexts.technicalDescent.size)
        assertTrue(D37PracticeTexts.technicalDescent[0].contains("loin"))
        assertTrue(D37PracticeTexts.technicalDescent[1].contains("pas courts"))
        assertTrue(D37PracticeTexts.technicalDescent[2].contains("équilibre"))
        assertTrue(D37PracticeTexts.technicalDescent[3].contains("déclarés"))
        assertTrue(D37PracticeTexts.technicalDescent[4].contains("jamais sans déclaration explicite"))
        assertEquals(4, D37PracticeTexts.nightChecklist.size)
        assertTrue(D37PracticeTexts.nightChecklist[0].contains("secours chargés"))
        assertTrue(D37PracticeTexts.nightChecklist[1].contains("de jour"))
        assertTrue(D37PracticeTexts.nightChecklist[2].contains("heure de retour"))
        assertTrue(D37PracticeTexts.nightChecklist[3].contains("chaud"))
        assertTrue(D37PracticeTexts.NIGHT_INCOMPLETE.contains("reste de jour"))
        assertFalse(Regex("\\d").containsMatchIn((D37PracticeTexts.technicalDescent + D37PracticeTexts.nightChecklist).joinToString()))
    }
}
