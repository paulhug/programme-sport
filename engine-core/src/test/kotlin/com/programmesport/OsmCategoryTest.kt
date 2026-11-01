package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** DIRECTION-IA §10 — les étapes génériques d'un itinéraire de l'Assistant partent vers OpenStreetMap, les noms propres non. */
class OsmCategoryTest {
    @Test fun genericStopsAreCategoriesAndProperNamesAreNot() {
        assertEquals(OsmPlaces.Category.WATER, OsmPlaces.category("point d'eau"))
        assertEquals(OsmPlaces.Category.WATER, OsmPlaces.category("Fontaine"))
        assertEquals(OsmPlaces.Category.WATER, OsmPlaces.category("remplir ma gourde"))
        assertEquals(OsmPlaces.Category.BAKERY, OsmPlaces.category("une boulangerie"))
        assertEquals(OsmPlaces.Category.TOILETS, OsmPlaces.category("toilettes"))
        assertEquals(OsmPlaces.Category.VIEWPOINT, OsmPlaces.category("point de vue"))
        assertEquals(OsmPlaces.Category.BEACH, OsmPlaces.category("plage"))
        assertNull(OsmPlaces.category("Calanque de Sugiton"))
        assertNull(OsmPlaces.category("Fontaine de Vaucluse"))
        assertNull(OsmPlaces.category("Boulangerie Jeanne"))
    }

    @Test fun theBoxAroundTheStartStaysWithinTheExplorerLimit() {
        val marseille = GeoPoint(43.2100, 5.4480)
        val ready = OsmPlaces.around(marseille, 6000) as OsmPlaces.BoxDecision.Ready
        assertTrue(ready.box.south < 43.16 && ready.box.north > 43.26)
        assertTrue(OsmPlaces.around(marseille, 15000) is OsmPlaces.BoxDecision.Ready)
        assertTrue("au-delà de 0,25 degré carré, rien ne part", OsmPlaces.around(marseille, 40000) is OsmPlaces.BoxDecision.Refused)
    }

    @Test fun oneCategoryPerQueryAndPotabilityIsNeverInvented() {
        val box = OsmPlaces.Box(43.15, 5.37, 43.27, 5.53)
        val q = OsmPlaces.categoryQuery(box, OsmPlaces.Category.WATER)
        assertTrue(q.contains("drinking_water")); assertFalse(q.contains("bakery")); assertTrue(q.contains("(43.15,5.37,43.27,5.53)"))
        val reply = """{"osm3s":{"timestamp_osm_base":"2026-11-01T00:00:00Z"},"elements":[
            {"type":"node","lat":43.21,"lon":5.45,"tags":{"amenity":"drinking_water"}},
            {"type":"node","lat":43.22,"lon":5.46,"tags":{"natural":"spring"}}]}"""
        val parse = OsmPlaces.parse(reply, "2026-11-01")
        assertEquals(2, parse.places.size)
        assertEquals("Potabilité inconnue.", parse.places[0].waterFr)
        assertTrue(OsmPlaces.categoryUrl(box, OsmPlaces.Category.BAKERY).startsWith("https://overpass-api.de/api/interpreter?data="))
    }
}
