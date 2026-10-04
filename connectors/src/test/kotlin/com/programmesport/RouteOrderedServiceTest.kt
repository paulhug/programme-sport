package com.programmesport

import java.net.URLDecoder
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteOrderedServiceTest {
    @Test fun controllerKeepsOrderedDestinationAndOneAttemptWithoutLoopTarget()=runBlocking {
        val a=GeoPoint(44.66,6.77);val b=RouteMath.destination(a,400.0,90.0);val c=RouteMath.destination(b,400.0,180.0)
        val points=listOf(a,b,c);val urls=mutableListOf<String>()
        val response=buildJsonObject {
            put("profile","pedestrian");put("distance",800)
            putJsonObject("geometry") { put("type","LineString");putJsonArray("coordinates") { points.forEach { p->addJsonArray { add(p.lon);add(p.lat) } } } }
        }.toString()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val controller=RouteController(scope,RouteService { url->
            urls+=URLDecoder.decode(url,"UTF-8")
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC optional relief unavailable")
            response
        })
        try {
            controller.calculate(RouteRequest(a,shape=RouteShape.ORDERED,waypoints=listOf(RouteWaypoint("b","B",b),RouteWaypoint("c","C",c))))
            val s=controller.state.value
            assertNull(s.error);assertEquals(1,s.routes.size);assertEquals(1,s.attempts.size)
            assertFalse(s.selected!!.closed);assertEquals("Parcours par étapes",s.selected!!.name)
            assertTrue(urls.first().contains("end=${c.lon},${c.lat}"));assertTrue(urls.first().contains("intermediates=${b.lon},${b.lat}"))
            assertEquals(2,urls.size);assertTrue(s.selected!!.notes.any { it.contains("indisponible") })
        } finally { scope.cancel() }
    }
    @Test fun autocompleteDisambiguatesAndBiasesNearbyWithoutInventingCoordinates()=runBlocking {
        var seen=""
        val service=RouteService { seen=URLDecoder.decode(it,"UTF-8");"""{"status":"OK","results":[{"x":6.811687,"y":44.61678,"names":["Lac Sainte-Anne"],"city":"Ceillac","zipcode":"05600","kind":"lac"},{"x":181,"y":95,"names":["Invalid"]}]}""" }
        val places=service.search("Lac Sainte-Anne",around=GeoPoint(44.667,6.777),autocomplete=true)
        assertEquals("Lac Sainte-Anne — Ceillac, 05600, France",places.single().label)
        assertEquals(6.811687,places.single().point.lon,0.0)
        assertTrue(seen.contains("lonlat=6.777,44.667"));assertTrue(seen.contains("maximumResponses=15"))
    }
}
