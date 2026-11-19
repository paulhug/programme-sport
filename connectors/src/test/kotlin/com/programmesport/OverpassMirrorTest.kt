package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OverpassMirrorTest {
    private val box = OsmPlaces.Box(50.60, 3.00, 50.66, 3.10)
    private val ok = """{"osm3s":{"timestamp_osm_base":"2026-11-19"},"elements":[{"type":"node","id":1,"lat":50.62,"lon":3.06,"tags":{"leisure":"track","name":"Piste du stade"}}]}"""

    @Test fun anUnreachableMainInstanceFallsBackToTheMirror(): Unit = runBlocking {
        val asked = mutableListOf<String>()
        val search = OsmSearch { url -> asked += java.net.URI(url).host; if (url.contains(OsmPlaces.HOST)) throw java.net.SocketTimeoutException("connect") else ok }
        val parse = search.lookup(box, OsmPlaces.Category.TRACK, "2026-11-19")
        assertFalse(parse.failed); assertEquals("Piste du stade", parse.places.single().name)
        assertEquals(listOf(OsmPlaces.HOST, OsmPlaces.MIRROR), asked)
    }

    @Test fun bothDownMeansNoPlaceAndOnlyListedHostsArePermitted(): Unit = runBlocking {
        assertTrue(OsmSearch { throw java.io.IOException("down") }.lookup(box, OsmPlaces.Category.TRACK, "d").failed)
        assertEquals(OsmPlaces.MIRROR, MapNetworkPolicy.url(OsmPlaces.categoryUrl(box, OsmPlaces.Category.PARK, host = OsmPlaces.MIRROR), MapChannel.PLACES).host)
        assertThrows(IllegalArgumentException::class.java) { OsmPlaces.categoryUrl(box, OsmPlaces.Category.PARK, host = "overpass.example") }
    }
}
