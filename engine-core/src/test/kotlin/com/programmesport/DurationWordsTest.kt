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

    @Test fun aDistanceWithADurationIsARaceGoalNotASession() {
        val world = AssistantTestProfile.world()
        assertNotEquals(AssistantTopic.ADAPT_SESSION, AssistantTurnPlanner.plan("je veux un programme pour courir 23 km en 1 h 45", world).topic)
        assertEquals(AssistantTopic.ADAPT_SESSION, AssistantTurnPlanner.plan("Fais-moi un programme de 90 min", world).topic)
    }
}
