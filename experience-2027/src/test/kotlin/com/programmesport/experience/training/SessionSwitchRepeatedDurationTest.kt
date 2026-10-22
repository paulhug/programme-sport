package com.programmesport.experience.training

import org.junit.Assert.assertEquals
import org.junit.Test

/** L-CL-29 — une durée déjà refusée n'est jamais reproposée (CW-ENGINES-003 : « 16 min » annoncé pour 15, refusé à 16). */
class SessionSwitchRepeatedDurationTest {
    private fun scene(vararg minutes: Int?) = RefusalScene2027("Pas de séance en 15 min", emptyList(),
        minutes.map { RefusalAction2027(OnDemandAction2027.SEE_WITH_MINUTES, "Voir la séance en $it min", it) } +
            RefusalAction2027(OnDemandAction2027.SEE_EASY_RUN, "Voir une course facile"), emptyList(), emptyList(), false)

    @Test fun aLongerDurationIsOfferedOnceThenTheSameOneIsDropped() {
        val first = SessionSwitch.withoutRepeatedDuration(scene(16), 15)
        assertEquals(listOf(16, null), first.actions.map { it.minutes })
        val second = SessionSwitch.withoutRepeatedDuration(scene(16), 16)
        assertEquals(listOf(OnDemandAction2027.SEE_EASY_RUN), second.actions.map { it.action })
    }

    @Test fun aShorterOrUnknownDurationIsNeverOfferedAndOtherActionsStay() {
        val r = SessionSwitch.withoutRepeatedDuration(scene(10, null, 30), 20)
        assertEquals(listOf(30, null), r.actions.map { it.minutes })
        assertEquals(listOf(16), SessionSwitch.withoutRepeatedDuration(scene(16), null).actions.mapNotNull { it.minutes })
    }
}
