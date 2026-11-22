package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** D-24 : la durée d'une séance, sous toutes les formes écrites en recette. */
class DurationWordsTest {
    private fun m(s: String) = DurationWords.minutes(s)
    @Test fun everyWrittenFormGivesTheSameMinutes() {
        assertEquals(90, m("fais-moi un programme de 90 min"))
        assertEquals(90, m("programme de 90min de renfo"))
        assertEquals(90, m("une seance d'1h30 ce soir"))
        assertEquals(90, m("une seance d 1 h 30"))
        assertEquals(90, m("une heure et demie de velo"))
        assertEquals(90, m("1h et demie"))
        assertEquals(75, m("1 heure 15 de natation"))
        assertEquals(60, m("une heure de muscu"))
        assertEquals(120, m("2h de rando"))
        assertEquals(45, m("trois quarts d'heure"))
        assertEquals(30, m("une demi-heure"))
        assertEquals(45, m("45 minutes de footing"))
    }
    @Test fun distancesAndPacesAreNotDurations() {
        assertNull(m("courir 10 km"))
        assertNull(m("un 5 km"))
    }

    @Test fun explicitFrenchNumbersAndCombinedHoursKeepTheirExactValue() {
        val cases=mapOf("une minute" to 1,"neuf minutes" to 9,"onze minutes" to 11,"seize minutes" to 16,
            "dix-sept minutes" to 17,"vingt minutes" to 20,"vingt et une minutes" to 21,
            "trente-cinq minutes" to 35,"quarante-cinq minutes" to 45,"soixante et onze minutes" to 71,
            "quatre-vingts minutes" to 80,"quatre-vingt-une minutes" to 81,"quatre-vingt-dix-neuf minutes" to 99,
            "cent minutes" to 100,"cent vingt minutes" to 120,"cent soixante-dix-neuf minutes" to 179,
            "cent quatre-vingts minutes" to 180,"deux cent cinquante minutes" to 250,
            "deux heures trente" to 150,"une heure et vingt-cinq minutes" to 85,
            "une heure cinq" to 65,"une heure et quart" to 75,"deux heures moins le quart" to 105,
            "septante minutes" to 70,"nonante minutes" to 90,"vingt‑cinq minutes" to 25)
        cases.forEach { (text,value) -> assertEquals(text,value,m(text)) }
    }

    @Test fun unsupportedNumbersInvalidClockMinutesAndWrittenPacesDoNotBecomeASmallerDuration() {
        for(text in listOf("mille vingt minutes","deux mille trente minutes","1h90",
            "six minutes/km","six minutes / km","six minutes par kilometre","une heure trente minutes/km",
            "une heure trente kilometres","courir vingt kilometres")) assertNull(text,m(text))
        assertEquals(20,m("vingt minutes à une allure de six minutes/km"))
    }

    @Test fun negativeBudgetsAreNotMadePositiveWhileFrenchNumberHyphensAndMinusQuarterStayValid() {
        for(text in listOf("-20 minutes","−20 minutes","moins vingt minutes","moins de vingt minutes",
            "-vingt-cinq minutes","-1h30","1h-20 minutes","moins une heure","moins un quart d'heure"))
            assertNull(text,m(text))
        assertEquals(25,m("vingt-cinq minutes"))
        assertEquals(81,m("quatre-vingt-une minutes"))
        assertEquals(45,m("une heure moins le quart"))
        assertEquals(105,m("deux heures moins un quart"))
    }

    @Test fun aDistanceWithADurationIsARaceGoalNotASession() {
        val world = AssistantTestProfile.world()
        assertNotEquals(AssistantTopic.ADAPT_SESSION, AssistantTurnPlanner.plan("je veux un programme pour courir 23 km en 1 h 45", world).topic)
        assertEquals(AssistantTopic.ADAPT_SESSION, AssistantTurnPlanner.plan("Fais-moi un programme de 90 min", world).topic)
    }
}
