package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CommuneOutlineServiceTest {
    private val commune = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"nom_officiel":"Ceillac","code_insee":"05026"},
        "geometry":{"type":"MultiPolygon","coordinates":[[[[6.70,44.62],[6.85,44.62],[6.85,44.70],[6.70,44.70],[6.70,44.62]]]]}}]}"""
    private val chefLieu = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"code_insee_de_la_commune":"05026"},
        "geometry":{"type":"Point","coordinates":[6.7783,44.6667]}}]}"""

    @Test fun aSearchedCommuneGetsItsOfficialOutlineAndThePinMovesToTheVillage() = runBlocking {
        val asked = mutableListOf<String>()
        val outline = CommuneOutlineService { url -> asked += url; if ("chef_lieu" in url) chefLieu else commune }
            .read(GeoPoint(44.65, 6.80))!!
        assertEquals("Ceillac", outline.name)
        assertEquals(GeoPoint(44.6667, 6.7783), outline.chefLieu)
        assertEquals(1, outline.rings.size); assertEquals(5, outline.rings[0].size)
        assertEquals(44.62, outline.bounds.south, 1e-9); assertEquals(6.85, outline.bounds.east, 1e-9)
        assertTrue(asked.all { it.startsWith("https://data.geopf.fr/wfs/ows?") })
        assertTrue(asked[1].contains("05026"))
        assertTrue(outline.lineJson().contains("MultiLineString"))
    }

    @Test fun noCommuneOrAMalformedCodeGivesNoOutline() = runBlocking {
        assertNull(CommuneOutlineService { """{"features":[]}""" }.read(GeoPoint(44.65, 6.80)))
        val bad = commune.replace("05026", "05026' OR '1'='1")
        assertNull(CommuneOutlineService { bad }.read(GeoPoint(44.65, 6.80)))
    }
}
