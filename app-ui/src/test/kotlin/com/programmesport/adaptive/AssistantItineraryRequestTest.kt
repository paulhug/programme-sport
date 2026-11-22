package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class AssistantItineraryRequestTest {
    @Test fun explicitPlacesAndTravelSurviveFrenchNamesWithoutGuessedGeometryOrDistance() {
        val request = AssistantItineraries.parse("Prépare un trajet depuis Saint-Malo vers Rennes à pied.")!!
        assertEquals("Saint-Malo", request.departure)
        assertEquals("Rennes", request.arrival)
        assertEquals(TravelMode.WALK, request.travel)
        val origin = PlaceResult("Saint-Malo, Ille-et-Vilaine", GeoPoint(48.649, -2.025))
        val destination = PlaceResult("Rennes, Ille-et-Vilaine", GeoPoint(48.111, -1.68))
        val planned = request.route(origin, destination)
        assertEquals(origin.point, planned.origin)
        assertEquals(RouteShape.POINT_TO_POINT, planned.shape)
        assertEquals(TravelMode.WALK, planned.travel)
        assertEquals(destination.point, planned.waypoints.single().point)
        assertEquals(destination.label, planned.waypoints.single().label)
        assertNull(planned.distanceM)
        assertNull(planned.durationSeconds)
        assertNull(planned.paceSecondsPerKm)
    }

    @Test fun alternateFormAndAccentsDoNotTurnDestinationOrTravelIntoPartOfThePlaceName() {
        val request = AssistantItineraries.parse("Prépare un itinéraire de Montréal à Québec à vélo !")!!
        assertEquals("Montréal", request.departure)
        assertEquals("Québec", request.arrival)
        assertEquals(TravelMode.BIKE, request.travel)
    }

    @Test fun anUnknownPersonalLocationOrAMandatoryStopIsNeverSilentlyGuessedOrDropped() {
        assertNull(AssistantItineraries.parse("Prépare un trajet depuis ici vers Rennes"))
        assertNull(AssistantItineraries.parse("Prépare un trajet depuis chez moi vers Rennes"))
        assertEquals(listOf("Dijon"), AssistantItineraries.parse("Prépare un trajet depuis Paris vers Lyon via Dijon")!!.stops)
        assertEquals(listOf("Dijon"), AssistantItineraries.parse("Prépare un trajet depuis Paris vers Lyon en passant par Dijon")!!.stops)
        assertNull(AssistantItineraries.parse("Prépare un trajet depuis Paris"))
    }

    @Test fun imposedDoseAndStopsAreNeverSilentlyDiscardedByTheEndpointPath() {
        listOf("Prépare un trajet de 8 km depuis Paris vers Lyon",
            "Prépare un trajet depuis Paris vers Lyon en trente minutes").forEach {
            assertTrue(AssistantItineraries.candidate(it))
            assertNull(AssistantItineraries.parse(it))
        }
        assertFalse(AssistantItineraries.candidate("Pourquoi ce trajet depuis Paris vers Lyon ?"))
    }

    @Test fun theSolverOnlyReceivesTwoValidDistinctChosenCoordinates() {
        val request = AssistantItineraryRequest("Départ", "Arrivée", TravelMode.RUN)
        val origin = PlaceResult("Départ choisi", GeoPoint(48.0, 2.0))
        assertTrue(runCatching { request.route(origin, PlaceResult("Même point sous un autre nom", origin.point)) }.isFailure)
        assertTrue(runCatching { request.route(origin, PlaceResult("Coordonnée invalide", GeoPoint(99.0, 2.0))) }.isFailure)
    }
}
