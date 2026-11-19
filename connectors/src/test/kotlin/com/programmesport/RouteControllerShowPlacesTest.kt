package com.programmesport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

class RouteControllerShowPlacesTest {
    private val controller = RouteController(CoroutineScope(Dispatchers.Unconfined), RouteService(get = { error("aucun réseau attendu") }))

    @Test fun placesFromTheAssistantFillTheListWithoutLoadingOrError() {
        val park = PlaceResult("Parc Montsouris", GeoPoint(48.822, 2.338), kind = "Parc")
        controller.showPlaces(listOf(park))
        val s = controller.state.value
        assertEquals(listOf(park), s.places)
        assertFalse(s.loading); assertNull(s.error)
        assertEquals(RouteOperation.Kind.IMPORT, s.operation?.kind)
        assertTrue(s.routes.isEmpty())
    }

    @Test fun anEmptyListChangesNothing() {
        val before = controller.state.value
        controller.showPlaces(emptyList())
        assertEquals(before, controller.state.value)
    }
}
