package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** V1.1 : hors de France, la recherche de lieux répond par OpenStreetMap (Photon). */
class PhotonFallbackTest {
    private val photon = """{"features":[{"geometry":{"coordinates":[-0.1276,51.5072]},"properties":{"name":"London","country":"Royaume-Uni","type":"city","osm_value":"city"}}]}"""

    @Test fun emptyFrenchAnswerFallsBackToWorldwideResults() = runBlocking {
        val asked = mutableListOf<String>()
        val service = RouteService { url -> asked += url; if ("photon.komoot.io" in url) photon else """{"features":[]}""" }
        val found = service.search("Londres")
        assertEquals(1, found.size)
        assertEquals("London, Royaume-Uni", found.single().label)
        assertEquals(51.5072, found.single().point.lat, 1e-9)
        assertEquals("municipality", found.single().ignType)
        assertTrue(asked.first().startsWith("https://data.geopf.fr/"))
    }

    @Test fun aBrokenFallbackGivesNoResultNotACrash() = runBlocking {
        val service = RouteService { url -> if ("photon" in url) error("réseau") else """{"features":[]}""" }
        assertTrue(service.search("Londres").isEmpty())
    }

    @Test fun aMountainCommuneIsPlacedOnItsVillageNotTheMiddleOfItsTerritory() = runBlocking {
        val ign = """{"features":[{"geometry":{"type":"Point","coordinates":[6.80,44.62]},"properties":{"label":"Ceillac","name":"Ceillac","postcode":"05600","city":"Ceillac","type":"municipality"}}]}"""
        val village = """{"features":[{"geometry":{"coordinates":[6.7790,44.6680]},"properties":{"name":"Ceillac","country":"France","type":"city","osm_value":"village"}}]}"""
        val service = RouteService { url -> if ("photon" in url) village else ign }
        val found = service.search("Ceillac").first()
        assertEquals(44.6680, found.point.lat, 1e-9)
        assertEquals(6.7790, found.point.lon, 1e-9)
    }
}
