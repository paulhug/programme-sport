package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Réponses simulées, reprises des vraies réponses du 19/11 (Photon et IGN) pour des lieux hors de France. */
class ResolvePlaceAbroadTest {
    private fun photon(name: String, country: String, lon: Double, lat: Double, type: String = "city") =
        """{"features":[{"geometry":{"coordinates":[$lon,$lat]},"properties":{"name":"$name","country":"$country","type":"$type","osm_value":"town"}}]}"""
    private fun ign(vararg f: Triple<String, Double, Double>) = """{"features":[""" + f.joinToString(",") { (n, lon, lat) ->
        """{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":["$n"],"label":"$n","toponym":"$n"}}""" } + "]}"

    private fun service(photon: Map<String, String>, ign: String) = RouteService(get = { url ->
        when {
            url.contains("photon.komoot.io") -> photon.entries.firstOrNull { url.contains(java.net.URLEncoder.encode(it.key, "UTF-8").replace("+", "%20")) || url.contains(java.net.URLEncoder.encode(it.key, "UTF-8")) }?.value ?: """{"features":[]}"""
            else -> ign
        }
    })

    @Test fun foreignTownsResolveAbroadAndNeverToAFrenchLookAlike() = runBlocking {
        val photon = mapOf("Durrës" to photon("Durrës", "Albanie", 19.446, 41.313), "Kehl" to photon("Kehl", "Allemagne", 7.811, 48.573),
            "Cortina d'Ampezzo" to photon("Cortina d'Ampezzo", "Italie", 12.132, 46.568), "Briançon" to photon("Briançon", "France", 6.644, 44.898))
        val ign = ign(Triple("les Dures Terres", 2.088, 50.658), Triple("Kehl", 6.865, 48.882), Triple("Tour Cortina", 2.364, 48.824))
        val s = service(photon, ign)
        assertEquals(41.313, s.resolvePlace("Durrës")!!.point.lat, 0.01)
        assertTrue(s.resolvePlace("Kehl")!!.label.contains("Allemagne"))
        assertTrue(s.resolvePlace("Cortina d'Ampezzo")!!.label.contains("Italie"))
        assertEquals(6.644, s.resolvePlace("Briançon")!!.point.lon, 0.01)
    }

    @Test fun ignServesOnlyAMatchingNameWhenPhotonIsSilent() = runBlocking {
        val s = service(emptyMap(), ign(Triple("les Dures Terres", 2.088, 50.658)))
        assertNull(s.resolvePlace("Durrës"))
        val t = service(emptyMap(), ign(Triple("Briançon", 6.646, 44.895)))
        assertEquals(44.895, t.resolvePlace("Briancon")!!.point.lat, 0.01)
    }
}

class ResolvePlaceCountryTest {
    @Test fun aFrenchVillageIsRefusedWhenBelgiumIsAsked() = runBlocking {
        val s = RouteService(get = { url -> if (url.contains("photon"))
            """{"features":[{"geometry":{"coordinates":[3.2479,50.6086]},"properties":{"name":"Baisieux","countrycode":"FR","country":"France","osm_value":"village","type":"city"}}]}"""
            else """{"features":[]}""" })
        assertNull(s.resolvePlace("Baisieux", country = "BE"))
        assertEquals("FR", s.resolvePlace("Baisieux")!!.countryCode)
        val t = RouteService(get = { """{"features":[{"geometry":{"coordinates":[3.2795,50.6117]},"properties":{"name":"Estaimpuis","countrycode":"BE","country":"Belgique","osm_value":"village","type":"city"}}]}""" })
        assertEquals("BE", t.resolvePlace("Estaimpuis", country = "BE")!!.countryCode)
    }
}
