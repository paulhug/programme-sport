package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Test

/** Recette 20/11 : la recherche mondiale était refusée par la politique réseau, donc toujours vide sur le téléphone. */
class WorldSearchPolicyTest {
    @Test fun photonIsAnAllowedSearchHost() {
        val url = MapNetworkPolicy.url("https://photon.komoot.io/api/?q=Berlin&limit=10&lang=fr", MapChannel.ROUTING)
        assertEquals("photon.komoot.io", url.host)
    }
}
