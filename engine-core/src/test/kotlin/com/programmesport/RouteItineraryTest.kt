package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RouteItineraryTest {
    private val a=GeoPoint(44.666,6.775)
    private val b=RouteMath.destination(a,400.0,90.0)
    private val c=RouteMath.destination(b,400.0,180.0)
    private val d=RouteMath.destination(a,400.0,180.0)
    private fun request(shape:RouteShape,vararg stops:GeoPoint)=RouteRequest(a,travel=TravelMode.WALK,shape=shape,
        waypoints=stops.mapIndexed { i,p->RouteWaypoint("stop-$i","Étape $i",p) })
    private fun json(points:List<GeoPoint>)=buildJsonObject {
        put("profile","pedestrian");put("distance",points.zipWithNext().sumOf { RouteMath.distance(it.first,it.second) })
        putJsonObject("geometry") { put("type","LineString");putJsonArray("coordinates") { points.forEach { p->addJsonArray { add(p.lon);add(p.lat) } } } }
    }.toString()
    private fun reject(block:()->Unit) { try { block();fail("Must reject") } catch(_:IllegalArgumentException){} }
    @Test fun destinationsAndOrderedMultiStopsDoNotRequireReturnOrInventDistanceTarget() {
        val r=request(RouteShape.ORDERED,b,c,d)
        assertEquals(listOf(a,b,c,d),RouteItinerary.points(r))
        val parsed=RouteMath.parseRoute(json(listOf(a,b,c,d)),r,0)
        assertFalse(parsed.closed);assertNull(parsed.requestedDistanceM);assertEquals(r.waypoints,parsed.waypoints)
        assertEquals(parsed,Codec.json.decodeFromString<RunningRoute>(Codec.json.encodeToString(parsed)))
    }
    @Test fun sameRecipeCanBeClosedCircuitThenOnlyFirstDestination() {
        val circuit=request(RouteShape.CIRCUIT,b,c)
        assertEquals(listOf(a,b,c,a),RouteItinerary.points(circuit))
        assertTrue(RouteMath.parseRoute(json(listOf(a,b,c,a)),circuit,0).closed)
        val one=request(RouteShape.ORDERED,b)
        assertEquals(listOf(a,b),RouteItinerary.points(one))
        assertFalse(RouteMath.parseRoute(json(listOf(a,b)),one,0).closed)
    }
    @Test fun wrongEndpointOrReversedMandatoryOrderIsRejected() {
        reject { RouteMath.parseRoute(json(listOf(a,b,c)),request(RouteShape.ORDERED,d),0) }
        reject { RouteMath.parseRoute(json(listOf(a,c,b,d)),request(RouteShape.ORDERED,b,c,d),0) }
    }
    @Test fun outAndBackAndAlternateReturnUseExplicitWaypoints() {
        val back=request(RouteShape.OUT_AND_BACK,b,c)
        assertEquals(listOf(a,b,c,b,a),RouteItinerary.points(back))
        assertTrue(RouteMath.parseRoute(json(RouteItinerary.points(back)),back,0).outAndBack)
        val alternate=request(RouteShape.CIRCUIT,b,c,d)
        assertEquals(listOf(a,b,c,d,a),RouteItinerary.points(alternate))
        assertFalse(RouteMath.parseRoute(json(RouteItinerary.points(alternate)),alternate,0).outAndBack)
    }
    @Test fun deadSpurRejectedUnlessMandatoryStopOrRequestedReturn() {
        val spur=RouteMath.destination(b,300.0,0.0)
        val geometry=listOf(a,b,spur,b,c,d,a)
        reject { RouteQuality.inspect(geometry,RouteRequest(a,distanceM=2000.0)) }
        val required=request(RouteShape.CIRCUIT,spur,c,d)
        assertTrue(RouteQuality.inspect(geometry,required).repeatedM>250)
        assertTrue(RouteQuality.inspect(listOf(a,b,spur,b,a),request(RouteShape.OUT_AND_BACK,spur)).repeatedM>500)
    }
    @Test fun missingWaypointCannotBeFabricatedAtCrossingAndConsecutiveDuplicatesAreExplicit() {
        reject { RouteItinerary.points(request(RouteShape.ORDERED,b,b)) }
        val far=RouteMath.destination(c,1000.0,90.0)
        reject { RouteMath.parseRoute(json(listOf(a,b,c,d,a)),request(RouteShape.CIRCUIT,far),0) }
    }
    @Test fun realPublicCeillacLakeRecipesKeepRoutedAccessInsteadOfInventingShoreConnection() {
        // IGN public requests, 2026-10-04. No user/device location or health data.
        fun resource(name:String)=javaClass.getResourceAsStream("/ign-ceillac-$name-public.json")!!.bufferedReader().readText()
        val places=Codec.json.parseToJsonElement(resource("waypoints")).jsonArray.map { obj->
            obj.jsonObject.let { GeoPoint(it["y"]!!.jsonPrimitive.double,it["x"]!!.jsonPrimitive.double) }
        }
        val request=RouteRequest(places[0],travel=TravelMode.WALK,shape=RouteShape.CIRCUIT,waypoints=listOf(
            RouteWaypoint("anne","Lac Sainte-Anne — Ceillac",places[1]),RouteWaypoint("miroir","Lac Miroir — Ceillac",places[2])))
        val circuit=RouteMath.parseRoute(resource("circuit"),request,0)
        assertTrue(circuit.closed);assertEquals(15370.0,circuit.distanceM,0.1)
        val one=RouteMath.parseRoute(resource("oneway"),request.copy(shape=RouteShape.ORDERED,waypoints=request.waypoints.take(1)),0)
        assertFalse(one.closed);assertEquals(7406.4,one.distanceM,0.1)
        assertTrue(one.notes.any { it.contains("113 m") && it.contains("aucune liaison") })
        assertEquals(456,one.points.size) // no fabricated extra vertex to the lake centre
    }
    @Test fun explicitDestinationMayUseBoundedNetworkSnapButNeverFabricatesConnector() {
        val requested=RouteMath.destination(a,1800.0,90.0)
        val routed=RouteMath.destination(requested,250.0,180.0)
        val r=request(RouteShape.ORDERED,requested)
        val parsed=RouteMath.parseRoute(json(listOf(a,b,routed)),r,0)
        assertFalse(parsed.closed)
        assertTrue(parsed.notes.any { it.contains("250 m") && it.contains("aucune liaison") })
        assertEquals(routed,parsed.points.last())
        val tooFar=RouteMath.destination(requested,450.0,180.0)
        reject { RouteMath.parseRoute(json(listOf(a,b,tooFar)),r,0) }
    }

    @Test fun deadSpurWithSmallCoordinateJitterIsStillRejected() {
        val spur=RouteMath.destination(b,300.0,0.0)
        val returnNearB=RouteMath.destination(b,8.0,90.0)
        reject { RouteQuality.inspect(listOf(a,b,spur,returnNearB,c,d,a),RouteRequest(a,distanceM=2000.0)) }
    }

    @Test fun bicycleParallelGeometryIsNotRejectedByPedestrianJitterHeuristic() {
        val spur=RouteMath.destination(b,300.0,0.0)
        val returnNearB=RouteMath.destination(b,8.0,90.0)
        val result=RouteQuality.inspect(
            listOf(a,b,spur,returnNearB,c,d,a),
            RouteRequest(a,distanceM=2000.0,travel=TravelMode.BIKE),
        )
        assertEquals(0.0,result.unjustifiedSpurM,0.0)
    }

}
