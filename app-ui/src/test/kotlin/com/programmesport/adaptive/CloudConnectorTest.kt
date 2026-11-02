package com.programmesport.adaptive

import com.programmesport.*
import java.net.URL
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Only injected sources: these tests never contact a weather or routing service. */
class CloudConnectorTest {
    @Test fun weatherSendsOnlyTheNamedPlaceAndReturnsTheProviderMeasurements()=runBlocking {
        val calls=mutableListOf<URL>()
        val tool=WeatherTool { url ->
            calls+=url
            if(url.host.startsWith("geocoding")) """{"results":[{"name":"Annecy","country":"France","latitude":45.9,"longitude":6.1}]}"""
            else """{"daily":{"time":["2026-11-01"],"temperature_2m_max":[12],"temperature_2m_min":[4],"precipitation_sum":[2],"precipitation_probability_max":[60],"wind_speed_10m_max":[18],"weather_code":[61]}}"""
        }
        val result=tool.run(buildJsonObject {put("lieu","Annecy");put("jours",1)})
        assertEquals(2,calls.size)
        assertTrue(calls[0].query.contains("name=Annecy"));assertFalse(calls[0].query.contains("latitude"))
        assertTrue(calls[1].query.contains("latitude=45.9"));assertTrue(calls[1].query.contains("longitude=6.1"))
        assertTrue(result.text,result.text.contains("Open-Meteo")&&result.text.contains("2026-11-01")&&result.text.contains("4 à 12 °C")&&result.text.contains("2 mm"))
        assertTrue(result.actions.isEmpty())
    }
    @Test fun healthReturnsOnlyTheArchiveAnswerForTheRequestedPeriod()=runBlocking {
        val scopes=mutableListOf<AssistantHealthScope>()
        val tool=HealthTool(AssistantHealthPort { scope ->scopes+=scope;AssistantHealthAnswer("SYNTHETIC archive result",listOf("SYNTHETIC calculated fact")) },java.time.ZoneId.of("UTC"))
        val result=tool.run(buildJsonObject {put("question","comment a évolué ma FC au repos ce mois ?")})
        assertEquals(1,scopes.size)
        assertEquals(AssistantHealthNeed.RESTING_TREND,scopes.single().need)
        assertTrue(scopes.single().explicitPeriod)
        assertEquals("SYNTHETIC archive result\nSYNTHETIC calculated fact",result.text)
        assertTrue(result.actions.isEmpty())
        tool.run(JsonObject(emptyMap()));assertEquals(1,scopes.size)
    }
    @Test fun unsupportedFreeMetricsNeverInventAnArchiveRead()=runBlocking {
        var reads=0
        val tool=HealthTool(AssistantHealthPort { reads++;error("Unsupported read") })
        for(q in listOf("mon sommeil des 30 derniers jours","mon poids","mes pas")) {
            val result=tool.run(buildJsonObject {put("question",q)})
            assertTrue(result.text,result.text.contains("pas prise en charge"))
            assertTrue(result.actions.isEmpty())
        }
        assertEquals(0,reads)
        assertFalse(tool.spec.description.contains("Lit les mesures"))
    }
    @Test fun routeConnectorUsesTheExistingPlannerAndProposesAnUnsavedMap()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val fixture=javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().use {it.readText()}
        var calls=0;var namedPlace:String?=null
        val controller=RouteController(scope,RouteService {calls++;fixture})
        val tool=RouteTool(controller,geocode={ place->namedPlace=place;"SYNTHETIC Paris" to GeoPoint(48.8674,2.3637) },timeoutMs=5000)
        try {
            val result=tool.run(buildJsonObject {put("depart","SYNTHETIC Paris");put("distance_km",2.5);put("pratique","marche")})
            assertEquals("SYNTHETIC Paris",namedPlace);assertTrue(calls>0)
            assertTrue(controller.state.value.routes.isNotEmpty())
            assertTrue(result.text,result.text.contains("non enregistrés"))
            assertEquals(AssistantActions.OPEN_ROUTES,result.actions.single().kind)
            assertEquals(TravelMode.WALK,controller.state.value.routes.first().travel)
        } finally {scope.cancel()}
    }
}
