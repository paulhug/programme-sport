package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
class RouteTerrainUnknownRecipeTest {
    @Test fun blankNatureIsUnknownEvenWhenTheServiceSuppliesTheField() {
        val text=javaClass.getResourceAsStream("/ign-ceillac-oneway-public.json")!!.bufferedReader().readText()
        val root=Codec.json.parseToJsonElement(text).jsonObject
        fun unknown(v:JsonElement):JsonElement=when(v) {
            is JsonObject->JsonObject(v.mapValues {(k,x)->if(k=="nature")JsonPrimitive(" ")else unknown(x)})
            is JsonArray->JsonArray(v.map(::unknown));else->v
        }
        val coords=root["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        fun point(v:JsonElement)=GeoPoint(v.jsonArray[1].jsonPrimitive.double,v.jsonArray[0].jsonPrimitive.double)
        val request=RouteRequest(point(coords.first()),waypoints=listOf(RouteWaypoint("end","SYNTHETIC destination",point(coords.last()))),shape=RouteShape.POINT_TO_POINT,travel=TravelMode.WALK)
        val route=RouteMath.parseRoute(unknown(root).toString(),request,0)
        assertNull(route.trailShare)
        assertTrue(route.terrain.all {it.nature=="Nature non renseignée"})
        assertTrue(route.notes.any {it.contains("Nature de voie partiellement inconnue")})
    }
}
