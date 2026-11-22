package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Recette du 19/11 : la barre d'Explorer ne rendait que des lieux français. Réponses simulées IGN + Photon. */
class WorldSearchRankingTest {
    private fun photon(name: String, cc: String, lon: Double, lat: Double, value: String = "city", type: String = "city") =
        """{"geometry":{"coordinates":[$lon,$lat]},"properties":{"name":"$name","countrycode":"$cc","osm_key":"place","osm_value":"$value","type":"$type"}}"""
    private fun ign(name: String, city: String, lon: Double, lat: Double) =
        """{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":["$name"],"label":"$name","toponym":"$name","city":["$city"]}}"""
    private val photonAnswers = mapOf(
        "new york" to photon("New York", "US", -74.006, 40.7127),
        "berlin" to photon("Berlin", "DE", 13.3889, 52.5170),
        "moscou" to photon("Moscou", "RU", 37.6176, 55.7558),
        "jerusalem" to photon("Jérusalem", "IL", 35.2137, 31.7683),
    )
    private val ignAnswers = mapOf(
        "new york" to ign("Hotel New York", "Chessy", 2.785, 48.871),
        "berlin" to ign("Rue de Berlin", "Paris", 2.327, 48.880),
        "moscou" to ign("Rue de Moscou", "Paris", 2.322, 48.882),
        "jerusalem" to ign("Rue de Jérusalem", "Rennes", -1.67, 48.11),
    )
    private fun key(url: String) = java.net.URLDecoder.decode(url, "UTF-8").lowercase().let { u ->
        photonAnswers.keys.firstOrNull { k -> java.text.Normalizer.normalize(u, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").contains(k) } }
    private val service = RouteService(get = { url ->
        val k = key(url)
        if (url.contains("photon.komoot.io")) """{"features":[${k?.let { photonAnswers[it] } ?: ""}]}"""
        else if (url.contains("geocodage")) """{"type":"FeatureCollection","features":[${k?.let { ignAnswers[it] } ?: ""}]}"""
        else error("hôte inattendu $url")
    })

    @Test fun capitalsComeBeforeFrenchLookAlikes() = runBlocking {
        for ((query, cc) in listOf("New York" to "US", "New York city" to "US", "Berlin" to "DE", "Moscou" to "RU", "Jérusalem" to "IL")) {
            val first = service.search(query, placesOnly = true).first()
            assertEquals(query, cc, first.countryCode)
        }
        // Le sosie français reste proposé, après.
        assertTrue(service.search("New York", placesOnly = true).any { it.label.contains("Hotel New York") })
    }

    @Test fun anAddressStaysFrenchFirst() {
        val merged = service.mergeRanked("12 rue de Berlin", listOf(PlaceResult("12 Rue de Berlin, Paris", GeoPoint(48.88, 2.327), ignType = "housenumber")),
            listOf(PlaceResult("Berlin, Allemagne", GeoPoint(52.517, 13.389), countryCode = "DE", importance = 8.0)), null)
        assertEquals("FR", merged.first().countryCode)
    }

    @Test fun anExactFrenchCommuneLeadsAWorldTownOfTheSameName() {
        val merged = service.mergeRanked("Saint-Malo", listOf(PlaceResult("Saint-Malo", GeoPoint(48.649, -2.026), ignType = "municipality")),
            listOf(PlaceResult("Saint-Malo, France", GeoPoint(48.65, -2.02), countryCode = "FR", importance = 6.0)), null)
        assertEquals(1, merged.size); assertEquals("municipality", merged.single().ignType)
    }

    @Test fun twoIdenticalLabelsAreOneLineEvenFarApart() {
        val merged = service.mergeRanked("New York", emptyList(), listOf(
            PlaceResult("New York, United States", GeoPoint(40.713, -74.006), countryCode = "US", importance = 9.0),
            PlaceResult("New York, United States", GeoPoint(42.9, -75.5), countryCode = "US", importance = 7.0),
            PlaceResult("New York, Lincolnshire, United Kingdom", GeoPoint(53.07, -0.14), countryCode = "GB", importance = 4.0)), null)
        assertEquals(2, merged.size); assertEquals(40.713, merged.first().point.lat, 1e-6)
    }
}
