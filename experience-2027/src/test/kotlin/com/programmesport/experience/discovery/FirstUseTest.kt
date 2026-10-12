package com.programmesport.experience.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R21 (D6 §6 à §8) : scénarios de première utilisation, sans Android. */
class FirstUseTest {
    private val fresh = FirstUseFacts(activitiesRecorded = 0, liveSession = false, firstSessionIsCalibration = true)

    @Test fun aFreshInstallExplainsTheCalibrationOnTodayOnly() {
        assertEquals(FirstUse.TODAY_CALIBRATION, FirstUse.hint(FirstUseScreen.TODAY, fresh, emptySet()))
        FirstUseScreen.entries.filter { it != FirstUseScreen.TODAY }.forEach { assertNull(it.name, FirstUse.hint(it, fresh, emptySet())) }
    }

    @Test fun aFirstFinishedSessionRetiresTheHintWithoutAnyClose() =
        assertNull(FirstUse.hint(FirstUseScreen.TODAY, fresh.copy(activitiesRecorded = 1), emptySet()))

    /** Premier objectif créé : la proposition n'est plus une prise de repères, l'explication ne serait plus vraie. */
    @Test fun aProposalThatIsNotACalibrationIsNeverExplainedAsOne() =
        assertNull(FirstUse.hint(FirstUseScreen.TODAY, fresh.copy(firstSessionIsCalibration = false), emptySet()))

    @Test fun aClosedHintStaysClosed() =
        assertNull(FirstUse.hint(FirstUseScreen.TODAY, fresh, setOf(FirstUse.TODAY_CALIBRATION.id)))

    @Test fun nothingIsShownDuringALiveSession() =
        assertNull(FirstUse.hint(FirstUseScreen.TODAY, fresh.copy(liveSession = true), emptySet()))

    @Test fun atMostOneHintPerScreenTheFirstRuleWins() {
        val second = FirstUseHint("today.other", FirstUseScreen.TODAY, "Autre", "Autre texte.")
        val rules = FirstUse.rules + FirstUseRule(second) { true }
        assertEquals(FirstUse.TODAY_CALIBRATION, FirstUse.hint(FirstUseScreen.TODAY, fresh, emptySet(), rules))
        assertEquals("fermer la première découvre la suivante, une seule à la fois", second,
            FirstUse.hint(FirstUseScreen.TODAY, fresh, setOf(FirstUse.TODAY_CALIBRATION.id), rules))
    }

    @Test fun hintsAreUniqueShortAndInventNoPersonalFact() {
        val ids = FirstUse.rules.map { it.hint.id }
        assertEquals(ids.size, ids.toSet().size)
        FirstUse.rules.forEach { r ->
            assertTrue(r.hint.bodyFr, r.hint.bodyFr.length <= 220)
            assertTrue("aucun chiffre personnel : ${r.hint.bodyFr}", r.hint.bodyFr.none(Char::isDigit))
        }
    }
}
