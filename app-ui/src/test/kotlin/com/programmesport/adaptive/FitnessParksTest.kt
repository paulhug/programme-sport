package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class FitnessParksTest {
    @Test fun nearbyCentersShareOneCellAndItsBoxCoversTheScreen() {
        val (a, box) = FitnessParks.cell(GeoPoint(48.8365, 2.3815)) // Bercy
        assertEquals(a, FitnessParks.cell(GeoPoint(48.8380, 2.3790)).first)
        assertTrue(box.south < 48.8365 && box.north > 48.8365 && box.west < 2.3815 && box.east > 2.3815)
        assertTrue(OsmPlaces.decide(listOf(GeoPoint(box.south, box.west), GeoPoint(box.north, box.east))) is OsmPlaces.BoxDecision.Ready)
    }

    @Test fun placesBecomeTappableFitnessPoints() {
        val json = Codec.json.parseToJsonElement(FitnessParks.geoJson(listOf(
            OsmPlaces.Place("Parc de musculation de Bercy", "PRACTICAL", 48.8355, 2.3830, "", "", "")))).jsonObject
        val f = json.getValue("features").jsonArray.single().jsonObject
        assertEquals("fitness_station", f.getValue("properties").jsonObject.getValue("class").jsonPrimitive.content)
        val poi = MapPoiReading.from(mapOf("class" to "fitness_station", "name" to "Parc de musculation de Bercy"), GeoPoint(48.8355, 2.3830))!!
        assertEquals(MapPoi.Kind.FITNESS, poi.kind); assertEquals("Parc de musculation de Bercy", poi.nameFr)
    }

    @Test fun styleDeclaresAnEmptyGeoJsonSourceFedLater() {
        val doc = Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.OSM), null, emptyList(), null, null, emptyList(), null, false,
            themes = setOf(MapTheme.FITNESS))).jsonObject
        assertEquals("geojson", doc.getValue("sources").jsonObject.getValue("theme-fitness-src").jsonObject.getValue("type").jsonPrimitive.content)
        val layer = doc.getValue("layers").jsonArray.map { it.jsonObject }.single { it.getValue("id").jsonPrimitive.content == "theme-fitness" }
        assertFalse(layer.containsKey("source-layer")); assertEquals(MapTheme.FITNESS, mapThemeOfLayer("theme-fitness-labels"))
    }
}
