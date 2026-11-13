package com.programmesport.adaptive

import com.programmesport.Block
import com.programmesport.experience.training.*
import org.junit.Assert.*
import org.junit.Test

class SessionReviewFactsTest {
    private fun report(lines: List<ReportLine>, done: Int = 1) = SessionReport(
        "synthetic", "Séance de démonstration", "13 novembre", "Séance partiellement réalisée", true, false,
        "Durée inconnue", lines, ReportTotals(done, 3, null, null), emptyList(), emptyList(), emptyList(), emptyList(),
    )

    @Test fun actualDoseAndDeviationAreGivenTogetherWithoutAnInventedNextLoad() {
        val line = ReportLine("b", "bench", "Développé couché", Block.MAIN, "Travail", "3 × 8 à 60 kg",
            LineStatus.PARTIAL, "Partiel · 1 sur 3",
            listOf(SetCompare("r1", 1, "6 répétitions · 55 kg · RPE 9", "−2 rép. · −5 kg par rapport à la cible", false)), false)
        val reading = sessionReviewFacts(report(listOf(line)))
        val facts = reading.factsFr.joinToString("\n")
        assertTrue(facts.contains("prévu : 3 × 8 à 60 kg"))
        assertTrue(facts.contains("6 répétitions · 55 kg · RPE 9"))
        assertTrue(reading.highlightsFr.single().contains("−2 rép. · −5 kg"))
        assertFalse(facts.contains("57,5"))
        assertFalse(facts.contains("RIR"))
    }

    @Test fun noResultStaysEmptyAndUnknownTimeStaysUnknown() {
        val reading = sessionReviewFacts(report(emptyList(), done = 0))
        assertEquals("Séries validées : 0 sur 3 prévues dans la séance actuelle.", reading.leadFr)
        assertTrue(reading.highlightsFr.isEmpty())
        assertTrue("Durée inconnue" in reading.factsFr)
        assertFalse(reading.factsFr.any { it.contains("RPE") || it.contains("kg") })
    }

    @Test fun withoutADoseDeviationTheLastRecordedSetRemainsVisible() {
        val line = ReportLine("b", "bench", "Développé couché", Block.MAIN, "Travail", "3 × 8 à 60 kg",
            LineStatus.PARTIAL, "Partiel · 2 sur 3", listOf(
                SetCompare("r1", 1, "8 répétitions · 60 kg", null, false),
                SetCompare("r2", 2, "8 répétitions · 60 kg · RPE 9", null, false),
            ), false)
        val reading = sessionReviewFacts(report(listOf(line), done = 2))
        assertEquals(listOf("Développé couché, dernière série validée : 8 répétitions · 60 kg · RPE 9."), reading.highlightsFr)
        assertFalse(reading.highlightsFr.any { it.contains("progrès") || it.contains("réussi") })
    }
}
