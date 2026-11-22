package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

/** La fiche d'un point touché : propriétés OpenMapTiles réelles (audit du 19/11) lues en français, rien d'inventé. */
class MapPoiReadingTest {
    private val at = GeoPoint(45.92, 6.87)

    @Test fun everyLayerClassBecomesAFrenchCategory() {
        fun category(cls: String, sub: String) = MapPoiReading.from(mapOf("class" to cls, "subclass" to sub), at)?.categoryFr
        assertEquals("Point d'eau potable", category("drinking_water", "drinking_water"))
        assertEquals("Toilettes", category("toilets", "toilets"))
        assertEquals("Refuge", category("lodging", "alpine_hut"))
        assertEquals("Abri", category("shelter", "shelter"))
        assertEquals("Camping", category("campsite", "camp_site"))
        assertEquals("Aire de camping-car", category("campsite", "caravan_site"))
        assertEquals("Sommet", category("peak", ""))
        assertNull("une boutique n'est pas un point de calque", category("shop", "bakery"))
    }

    @Test fun nameAltitudeAndDistanceAreShownOnlyWhenKnown() {
        val peak = MapPoiReading.from(mapOf("class" to "peak", "name" to "Aiguille du Midi", "name:fr" to "Aiguille du Midi", "ele" to 3842), at,
            from = GeoPoint(45.93, 6.87))!!
        assertEquals("Aiguille du Midi", peak.nameFr)
        assertEquals(3842, peak.altitudeM)
        assertEquals("Sommet · 3842 m d'altitude · à 1,1 km de toi", MapPoiReading.detailFr(peak))
        val water = MapPoiReading.from(mapOf("class" to "drinking_water", "subclass" to "drinking_water", "ele" to 99999), at)!!
        assertNull("sans nom, la catégorie sert de titre", water.nameFr)
        assertNull("une altitude hors bornes n'est pas affichée", water.altitudeM)
        assertEquals("", MapPoiReading.detailFr(water))
    }

    @Test fun shortDistancesRoundToTenMetres() {
        assertEquals("350 m", MapPoiReading.distanceFr(347.0))
        assertEquals("10 m", MapPoiReading.distanceFr(2.0))
        assertEquals("2,5 km", MapPoiReading.distanceFr(2480.0))
    }

    @Test fun anInvalidPointGivesNoNotice() {
        assertNull(MapPoiReading.from(mapOf("class" to "toilets"), GeoPoint(Double.NaN, 0.0)))
    }

    @Test fun anAthleticsTrackOpensItsCard() {
        val ring = MapPoiReading.from(mapOf("class" to "track"), GeoPoint(48.836, 2.381))!!
        assertEquals(MapPoi.Kind.TRACK, ring.kind); assertEquals("Piste d'athlétisme", ring.categoryFr)
        val stadium = MapPoiReading.from(mapOf("class" to "athletics", "subclass" to "athletics", "name" to "Stade Charléty"), GeoPoint(48.818, 2.346))!!
        assertEquals("Stade Charléty", stadium.nameFr); assertEquals(MapPoi.Kind.TRACK, stadium.kind)
    }

    @Test fun pitchesAndUnnamedTracksGetAUsefulWebLinkWithoutThePersonsPosition() {
        val pitch = MapPoiReading.from(mapOf("class" to "pitch", "subclass" to "soccer", "name" to "Stade Léo Lagrange"), GeoPoint(48.83, 2.40))!!
        assertEquals(MapPoi.Kind.PITCH, pitch.kind); assertEquals("Terrain de football", pitch.categoryFr)
        assertTrue(mapPoiWebUrl(pitch).startsWith("https://duckduckgo.com/?q=Stade+L"))
        val ring = MapPoiReading.from(mapOf("class" to "track"), GeoPoint(48.836, 2.381))!!
        assertEquals("https://www.openstreetmap.org/?mlat=48.83600&mlon=2.38100#map=18/48.83600/2.38100", mapPoiWebUrl(ring))
    }
}
