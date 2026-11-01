package com.programmesport

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class OutingPrepTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun near(expected: LocalTime, actual: LocalTime, minutes: Int = 4) =
        assertTrue("$actual au lieu de $expected", abs(java.time.Duration.between(expected, actual).toMinutes()) <= minutes)

    @Test fun sunTimesMatchTheAlmanac() {
        // Paris, solstice d'été : lever 05:47, coucher 21:58 (heure d'été).
        val june = OutingPrep.sun(LocalDate.of(2026, 6, 21), GeoPoint(48.8566, 2.3522), paris)!!
        near(LocalTime.of(5, 47), june.sunrise.toLocalTime()); near(LocalTime.of(21, 58), june.sunset.toLocalTime())
        // Paris, solstice d'hiver : lever 08:42, coucher 16:56.
        val december = OutingPrep.sun(LocalDate.of(2026, 12, 21), GeoPoint(48.8566, 2.3522), paris)!!
        near(LocalTime.of(8, 42), december.sunrise.toLocalTime()); near(LocalTime.of(16, 56), december.sunset.toLocalTime())
    }

    @Test fun polarDaysHaveNoSunset() {
        assertNull(OutingPrep.sun(LocalDate.of(2026, 6, 21), GeoPoint(78.2, 15.6), ZoneId.of("Arctic/Longyearbyen")))
    }

    @Test fun theDaylightMarginComparesTheReturnWithSunset() {
        val sun = OutingPrep.sun(LocalDate.of(2026, 12, 21), GeoPoint(48.8566, 2.3522), paris)!!
        val start = LocalDate.of(2026, 12, 21).atTime(15, 0).atZone(paris)
        assertTrue(OutingPrep.daylightMarginMinutes(start, 90, sun) in 20L..30L)
        assertTrue(OutingPrep.daylightMarginMinutes(start, 180, sun) < 0)
    }

    @Test fun theWeatherCoversOnlyTheOutingHours() {
        val json = """{"hourly":{"time":["2026-11-01T08:00","2026-11-01T09:00","2026-11-01T10:00","2026-11-01T11:00","2026-11-01T12:00"],
            "temperature_2m":[9.0,11.2,13.4,15.0,16.1],"precipitation_probability":[0,10,40,20,0],"wind_speed_10m":[5,8,12,30,10],"weather_code":[0,1,61,3,3]}}"""
        val hours = OutingPrep.parseHourly(json)
        assertEquals(5, hours.size)
        val w = OutingPrep.window(hours, LocalDateTime.of(2026, 11, 1, 9, 20), 100)
        assertEquals(listOf(9, 10, 11), w.map { it.at.hour })
        assertEquals("Météo pendant la sortie (09:00–11:00) : peu nuageux, puis pluie, puis couvert, 11 à 15 °C, risque de pluie jusqu'à 40 %, vent jusqu'à 30 km/h. Source : Open-Meteo.",
            OutingPrep.weatherFr(w))
        assertTrue(OutingPrep.parseHourly("cassé").isEmpty())
    }

    @Test fun waterNearTheRouteIsPlacedByKilometre() {
        val route = (0..20).map { GeoPoint(43.20 + it * 0.001, 5.45) } // ~2,2 km vers le nord
        fun place(name: String, lat: Double, lon: Double, kind: String = "WATER") = OsmPlaces.Place(name, kind, lat, lon, "osm", "Potabilité inconnue.", "")
        val stops = OutingPrep.waterAlong(route, listOf(
            place("Fontaine du col", 43.2152, 5.4502), place("Source lointaine", 43.21, 5.47), place("Épicerie", 43.205, 5.45, kind = "SUPPLY"),
            place("Robinet du parking", 43.2003, 5.4501)))
        assertEquals(listOf("Robinet du parking", "Fontaine du col"), stops.map { it.name })
        assertTrue(abs(stops[1].atKm - 1.67) < 0.1)
        assertTrue(OutingPrep.waterFr(stops, failed = false).contains("km 1,7 · Fontaine du col"))
        assertTrue(OutingPrep.waterFr(emptyList(), failed = false).contains("prévois ton eau"))
    }
}
