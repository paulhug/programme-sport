package com.programmesport
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
class RouteTerrainTest {
    private val fixture=javaClass.getResourceAsStream("/brouter-public-loop.json")!!.bufferedReader().readText()
    private fun request():RouteRequest {
        val c=Codec.json.parseToJsonElement(fixture).jsonObject["features"]!!.jsonArray[0].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray[0].jsonArray
        return RouteRequest(GeoPoint(c[1].jsonPrimitive.double,c[0].jsonPrimitive.double),travel=TravelMode.BIKE,distanceM=5000.0)
    }
    @Test fun publicBrouterPreservesSurfaceAndNodePassagesWithDistances() {
        val route=BicycleRoutes.parse(fixture,request(),0)
        assertTrue(route.terrain.isNotEmpty());assertTrue(route.terrain.any {it.surface=="asphalt"});assertTrue(route.terrain.any {it.barrier!=null})
        assertEquals(route.distanceM,route.terrain.sumOf {it.distanceM},maxOf(30.0,route.distanceM*.03))
    }
    @Test fun explicitNodeProhibitionCannotBeOverriddenByAllowedWayGeometry() {
        val blocked=fixture.replace("barrier=swing_gate motor_vehicle=no","barrier=swing_gate bicycle=no")
        assertNotEquals(blocked,fixture)
        assertThrows(IllegalArgumentException::class.java) {BicycleRoutes.parse(blocked,request(),0)}
    }
    @Test fun gradeUsesHorizontalDistancesAndNeverBridgesMissingElevations() {
        val a=GeoPoint(44.0,6.0,1000.0);val b=RouteMath.destination(a,100.0,90.0).copy(elevation=1010.0)
        val c=RouteMath.destination(b,100.0,90.0).copy(elevation=null)
        val result=RouteProfile.slopes(listOf(a,b,c,a))
        assertEquals(1,result.pairs);assertEquals(10.0,result.uphillPercent!!,.01);assertNull(result.downhillPercent)
        assertEquals(0,RouteProfile.slopes(listOf(a,a.copy(elevation=1100.0))).pairs)
    }
    @Test fun missingIgnAttributesKeepLengthWithoutShiftingFollowingTerrain() {
        val raw=javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val obj=Codec.json.parseToJsonElement(raw).jsonObject
        var ordinal=0
        val modified=JsonObject(obj+ ("portions" to JsonArray(obj["portions"]!!.jsonArray.map { portion ->
            val p=portion.jsonObject
            JsonObject(p+ ("steps" to JsonArray(p["steps"]!!.jsonArray.map { step ->
                if(ordinal++==1)JsonObject(step.jsonObject-"attributes") else step
            })))
        })))
        val request=RouteRequest(GeoPoint(48.8674,2.3637),distanceM=2500.0,paceSecondsPerKm=360)
        val original=RouteMath.parseRoute(raw,request,1000)
        val changed=RouteMath.parseRoute(modified.toString(),request,1000)
        assertEquals(original.points,changed.points)
        assertEquals(original.terrain.sumOf { it.distanceM },changed.terrain.sumOf { it.distanceM },.001)
        assertEquals("Nature non renseignée",changed.terrain[1].nature);assertNull(changed.terrain[1].access)
        assertEquals(original.terrain.drop(2),changed.terrain.drop(2))
    }

}
