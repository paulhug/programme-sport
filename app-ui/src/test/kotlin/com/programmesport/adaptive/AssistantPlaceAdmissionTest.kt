package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class AssistantPlaceAdmissionTest {
    private val point=PlaceResult("Synthetic named point",GeoPoint(44.0,6.0),kind="poi",categories=listOf("refuge"))
    @Test fun selectedPointMustStillBeTheExactCurrentProviderResultWithoutIndexOrCoordinateFallback() {
        assertEquals(point,AssistantPlaceAdmission.current(point,listOf(point)))
        assertNull(AssistantPlaceAdmission.current(point,emptyList()))
        assertNull(AssistantPlaceAdmission.current(point,listOf(point.copy(point=GeoPoint(45.0,7.0)))))
        assertNull(AssistantPlaceAdmission.current(point,listOf(point.copy(categories=listOf("commune")))))
        assertNull(AssistantPlaceAdmission.current(point,listOf(point.copy(label="Another point"))))
    }
    @Test fun providerAreasStreetsAndLocalitiesNeverBecomeExactAssistantOriginsOrWaypoints() {
        for(result in listOf(point.copy(categories=listOf("commune")),point.copy(ignType="municipality"),
            point.copy(categories=listOf("lac")),point.copy(ignType="street"),point.copy(ignType="locality"))) {
            assertFalse(result.toString(),AssistantPlaceAdmission.precise(result))
            assertNull(AssistantPlaceAdmission.current(result,listOf(result)))
        }
        val address=point.copy(categories=emptyList(),ignType="housenumber")
        assertTrue(AssistantPlaceAdmission.precise(address))
        assertTrue(AssistantPlaceAdmission.precise(point))
        assertFalse(AssistantPlaceAdmission.precise(point.copy(point=GeoPoint(Double.NaN,6.0))))
    }
    @Test fun typedItineraryUsesOnlyChosenPrecisePlacesAndCannotAcceptACentroidAtAnyStage() {
        val middle=point.copy(label="Synthetic intermediate",point=GeoPoint(44.005,6.01))
        val arrival=point.copy(label="Synthetic arrival",point=GeoPoint(44.01,6.02))
        val area=middle.copy(categories=listOf("commune"),ignType="municipality")
        val request=AssistantItineraryRequest("Departure","Arrival",TravelMode.WALK,stops=listOf("Intermediate"))
        val actual=request.route(point,arrival,listOf(middle))
        assertEquals(point.point,actual.origin)
        assertEquals(listOf(middle.point,arrival.point),actual.waypoints.map{it.point})
        assertTrue(runCatching {request.route(point,arrival,listOf(area))}.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching {request.route(area,arrival,listOf(middle))}.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching {request.route(point,area,listOf(middle))}.exceptionOrNull() is IllegalArgumentException)
    }

}
