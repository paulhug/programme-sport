package com.programmesport.experience.outdoor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Décision D3 : le contrat de la ligne de guidage refuse l'invention ; la politique d'alerte est celle du tableau. */
class OutdoorGuidanceTest {
    private fun fails(block: () -> Unit) = assertTrue(runCatching(block).isFailure)

    @Test fun aGuidanceLineGivesTheEtaWithItsSourceOrWhyNot() {
        GuidanceLine("À gauche", "120 m", "4,3 km", "≈ 38 min d'après votre allure mesurée", null, null)
        GuidanceLine(null, null, "4,3 km", null, "Arrivée non estimée : aucune allure mesurée encore.", null)
        fails { GuidanceLine("À gauche", "120 m", "4,3 km", null, null, null) }
        fails { GuidanceLine("À gauche", "120 m", "4,3 km", "≈ 38 min", "aucune allure", null) }
    }

    @Test fun aDistanceNeverComesWithoutItsManeuverAndNoTextIsBlank() {
        fails { GuidanceLine(null, "120 m", null, null, "inconnue", null) }
        fails { GuidanceLine(" ", null, null, null, "inconnue", null) }
        fails { OffRouteLine("", null, null) }
        fails { OffRouteLine("à 90 m du tracé", " ", null) }
    }

    @Test fun theDirectionToTheRouteIsNeverInvented() {
        assertEquals("Le tracé est au nord-est.", OutdoorGuidance.directionFr(OffRouteLine("à 90 m du tracé", "au nord-est", null)))
        assertNull(OutdoorGuidance.directionFr(OffRouteLine("à 90 m du tracé", null, null)))
    }

    @Test fun offRouteRemindsAtTwoThenFiveMinutesThenStops() {
        val e = GuidanceEvent.OFF_ROUTE
        assertEquals(1, OutdoorGuidance.alertsDue(e, 0))
        assertEquals(1, OutdoorGuidance.alertsDue(e, 119))
        assertEquals(2, OutdoorGuidance.alertsDue(e, 120))
        assertEquals(3, OutdoorGuidance.alertsDue(e, 300))
        assertEquals(3, OutdoorGuidance.alertsDue(e, 3_600))
    }

    @Test fun theDefaultPolicyIsQuietSoundOnlyForOffRouteAndDiscardedPositionsNeverVibrate() {
        GuidanceEvent.entries.forEach { e ->
            val r = OutdoorGuidance.rule(e)
            assertEquals("son par défaut : seulement hors tracé ($e)", e == GuidanceEvent.OFF_ROUTE, r.sound)
            assertTrue("au plus trois alertes ($e)", r.atSeconds.size <= 3)
        }
        val discarded = OutdoorGuidance.rule(GuidanceEvent.POSITIONS_DISCARDED)
        assertEquals(GuidanceVibration.NONE, discarded.vibration)
        assertEquals(0, OutdoorGuidance.alertsDue(GuidanceEvent.POSITIONS_DISCARDED, 600))
        assertFalse(OutdoorGuidance.rule(GuidanceEvent.SIGNAL_LOST).voice)
        assertEquals(1, OutdoorGuidance.alertsDue(GuidanceEvent.MANEUVER, 999))
    }
}
