package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * Recette du 20/11 : la recherche mondiale n'avait jamais marché sur le téléphone (photon.komoot.io absent de la
 * politique réseau) alors que les tests, au réseau simulé, passaient. Ici, chaque URL réellement construite par le code
 * passe par MapNetworkPolicy.url, sur le canal que le code emprunte, comme dans MapHttp.
 */
class NetworkPolicyHostsAuditTest {
    private val asked = mutableListOf<String>()
    private fun guarded(channel: MapChannel, body: (String) -> String): suspend (String) -> String = { url ->
        MapNetworkPolicy.url(url, channel) // lève si l'hôte ou le chemin n'est pas admis
        asked += url; body(url)
    }

    @Test fun everyPlaceSearchUrlPassesTheRoutingPolicy() = runBlocking {
        val service = RouteService(get = guarded(MapChannel.ROUTING) { u -> if (u.contains("photon")) """{"features":[]}""" else """{"features":[]}""" })
        service.search("Berlin", placesOnly = true)
        service.search("Lac Sainte-Anne", autocomplete = true)
        service.resolvePlace("Kehl"); service.resolvePlace("Durrës", country = "AL")
        val hosts = asked.map { java.net.URI(it).host }.toSet()
        assertTrue(hosts.toString(), "photon.komoot.io" in hosts && "data.geopf.fr" in hosts)
    }

    @Test fun everyOverpassUrlPassesThePlacesPolicyOnBothInstances() {
        val box = OsmPlaces.Box(48.83, 2.37, 48.84, 2.39)
        for (host in OsmPlaces.HOSTS) for (c in OsmPlaces.Category.entries) {
            val url = OsmPlaces.categoryUrl(box, c, if (c == OsmPlaces.Category.VILLAGE) "BE" else null, host)
            assertEquals(url, host, MapNetworkPolicy.url(url, MapChannel.PLACES).host)
        }
        assertEquals(OsmPlaces.HOST, MapNetworkPolicy.url(OsmPlaces.url(box), MapChannel.PLACES).host)
    }

    @Test fun routingUrlsPassTheRoutingPolicy() {
        val a = GeoPoint(45.92, 6.87); val b = GeoPoint(45.93, 6.88)
        for (url in listOf(BicycleRoutes.url(listOf(a, b), RunMode.EASY), BicycleRoutes.hikingUrl(listOf(a, b))))
            assertEquals("brouter.de", MapNetworkPolicy.url(url, MapChannel.ROUTING).host)
    }

    @Test fun aRefusedHostIsAnErrorNotASilentEmptyList() {
        assertThrows(IllegalArgumentException::class.java) { MapNetworkPolicy.url("https://api.open-meteo.com/v1/forecast", MapChannel.ROUTING) }
    }

    @Test fun aWorldSearchFailureLeavesAReadableCause() = runBlocking {
        val s = RouteService(get = { url -> if (url.contains("photon")) throw IllegalArgumentException("Adresse réseau non autorisée") else """{"features":[]}""" })
        s.search("Berlin", placesOnly = true)
        assertEquals("Recherche mondiale (Photon) indisponible : adresse refusée par la politique réseau", s.lastSearchFailureFr)
    }
}
