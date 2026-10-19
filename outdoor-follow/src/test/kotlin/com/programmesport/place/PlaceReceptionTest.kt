package com.programmesport.place

import com.programmesport.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceReceptionTest {
    @Test fun noSourceDoesNotBecomeACityOrARoad() {
        val invented = candidate("Paris")
        val admission = PlaceReception.admit("Paris", offlineIndexPresent = false, onlineResponseReceived = false, received = listOf(invented))
        assertTrue(admission.places.isEmpty())
        assertEquals(PlaceReception.NO_SOURCE, admission.code)
        assertTrue(admission.noticeFr!!.contains("Aucun lieu"))
        assertFalse(admission.noticeFr!!.contains("France"))
        assertFalse(admission.noticeFr!!.contains("Paris"))
    }

    @Test fun anEmptyAnswerIsNotCompleted() {
        val admission = PlaceReception.admit("Ceillac", offlineIndexPresent = true, onlineResponseReceived = false, received = emptyList())
        assertTrue(admission.places.isEmpty())
        assertEquals(PlaceReception.NO_HIT, admission.code)
        assertTrue(admission.noticeFr!!.contains("Aucune ville"))
        assertFalse(admission.noticeFr!!.contains("France"))
    }

    @Test fun aReceivedPlaceIsKeptAndABlankQueryIsNotSearched() {
        val place = candidate("Ceillac")
        val admission = PlaceReception.admit("Ceillac", offlineIndexPresent = false, onlineResponseReceived = true, received = listOf(place))
        assertEquals("Ceillac", admission.places.single().name)
        assertEquals(place.point, admission.places.single().point)
        assertNull(admission.code)
        val blank = PlaceReception.admit("  ", offlineIndexPresent = true, onlineResponseReceived = true, received = listOf(place))
        assertTrue(blank.places.isEmpty())
        assertEquals(PlaceReception.BLANK, blank.code)
    }

    private fun candidate(name: String) = PlaceSearch.Candidate(
        name, PlaceSearch.Category.COMMUNE, PlaceSearch.Precision.AREA, GeoPoint(44.67, 6.78),
        name, "05026", "05600", "FR", listOf("commune"), "index local", null,
    )
}
