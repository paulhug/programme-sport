package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.PlaceResult
import org.junit.Assert.*
import org.junit.Test

class PlaceSearchSelectionTest {
    private val first = PlaceResult("Rue du stade", GeoPoint(45.0, 6.0), "Village", "street", emptyList(), "street")

    @Test fun reorderingAndLateReplacementNeverReassignThePressedRowByIndex() {
        val second = first.copy(point = GeoPoint(45.01,6.0))
        val key = PlaceSearchSelection.key(first)
        assertEquals(first, PlaceSearchSelection.resolve(key, listOf(second, first)))
        assertNull(PlaceSearchSelection.resolve(key, listOf(second)))
        assertNotEquals(key, PlaceSearchSelection.key(first.copy(ignType = "municipality")))
        assertNotEquals(key, PlaceSearchSelection.key(first.copy(point = GeoPoint(45.0,6.00000001))))
    }

    @Test fun recentGroupingNeverSubstitutesNearbyCoordinatesForAnExactReceivedIdentity() {
        val neighbour = first.copy(point = GeoPoint(45.0001,6.0))
        assertTrue(PlaceSearchPresentation.samePlace(first, neighbour))
        assertNotEquals(PlaceSearchSelection.key(first), PlaceSearchSelection.key(neighbour))
        val displayed = PlaceSearchPresentation.results(listOf(neighbour), listOf(first), "stade")
        assertEquals("Fresh provider coordinates must replace the nearby recent entry",listOf(neighbour), displayed)
        assertNull(PlaceSearchSelection.resolve(PlaceSearchSelection.key(first), displayed))
        assertEquals(neighbour.point, PlaceSearchSelection.resolve(PlaceSearchSelection.key(neighbour), displayed)!!.point)
    }

    @Test fun aCapturedRowCannotResolveAfterItsLiveSourceWasCorrectedOrRemoved() {
        val corrected=first.copy(point=GeoPoint(45.0001,6.0))
        val key=PlaceSearchSelection.key(first)
        assertNull(PlaceSearchSelection.resolveCurrent(key,listOf(first),listOf(corrected)))
        assertNull(PlaceSearchSelection.resolveCurrent(key,listOf(first),emptyList()))
        assertEquals(first,PlaceSearchSelection.resolveCurrent(key,listOf(first),listOf(corrected,first)))
        assertNull(PlaceSearchSelection.resolveCurrent(PlaceSearchSelection.key(corrected),listOf(first),listOf(corrected)))
    }

    @Test fun recencyStillRanksFreshMatchingPlacesAndRemainsAvailableWithoutNetworkResults() {
        val other=first.copy(label="Rue de la gare",point=GeoPoint(45.01,6.0))
        val corrected=first.copy(point=GeoPoint(45.0001,6.0))
        assertEquals(listOf(corrected,other),PlaceSearchPresentation.results(listOf(other,corrected),listOf(first),"Rue"))
        assertEquals(listOf(first),PlaceSearchPresentation.results(emptyList(),listOf(first),"stade"))
        assertTrue(PlaceSearchPresentation.results(emptyList(),listOf(first),"introuvable").isEmpty())
    }
}
