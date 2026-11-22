package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.experience.outdoor.OutdoorCameraPose
import org.junit.Assert.*
import org.junit.Test

/** Passe 6 du S21+ (D4) : la vue retenue pour un autre parcours ne masque pas la boucle nouvellement sélectionnée. */
class RoutePlannerMapStateCameraTest {
    private val ubaye = OutdoorCameraPose(GeoPoint(44.58, 6.83), 13.0, 0.0, 0.0)

    @Test fun aViewKeptWithoutThisRouteIsNotRestoredForIt() {
        val state = RoutePlannerMapState()
        assertTrue(state.settled(ubaye, Any()))
        assertNull("boucle de l'Assistant : cadrage, pas l'ancienne vue", state.restoredCamera(null, "loop-1"))
        assertEquals("aucun parcours : la vue revient", ubaye, state.restoredCamera(null, null))
    }

    @Test fun aRotationOnTheSameRouteKeepsItsExactView() {
        val state = RoutePlannerMapState()
        state.observeRoute("loop-1")
        assertTrue(state.settled(ubaye, Any()))
        assertEquals(ubaye, state.restoredCamera(null, "loop-1"))
    }
}
