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
}
