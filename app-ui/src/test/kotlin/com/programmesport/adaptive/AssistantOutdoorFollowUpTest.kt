package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** Recette S21+ (D5) : « Plus court » après une boucle raccourcit la boucle, il ne propose pas une séance. */
class AssistantOutdoorFollowUpTest {
    private val loop = "Prépare une boucle de 10 km depuis Ceillac"

    @Test fun shorterOrLongerReusesTheLoopRequestWithAnotherDistance() {
        val shorter = AssistantOutdoorRequests.followUp("Plus court", loop)!!
        assertEquals("Prépare une boucle de 7,5 km depuis Ceillac", shorter)
        val intent = AssistantOutdoorRequests.resolve(shorter)!!.intent as AssistantExecutableIntent.Outdoor
        assertEquals(7_500.0, intent.distanceM!!, 1.0)
        assertEquals("Prépare une boucle de 12,5 km depuis Ceillac", AssistantOutdoorRequests.followUp("un peu plus long !", loop))
    }

    @Test fun nothingIsGuessedWithoutAPreviousLoop() {
        assertNull(AssistantOutdoorRequests.followUp("Plus court", null))
        assertNull(AssistantOutdoorRequests.followUp("Plus court", "Quelle séance aujourd'hui ?"))
        assertNull(AssistantOutdoorRequests.followUp("Une séance plus courte", loop))
    }
}
