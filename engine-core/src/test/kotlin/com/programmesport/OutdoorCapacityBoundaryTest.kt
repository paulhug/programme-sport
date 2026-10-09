package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Structural stress cases, not frame-rate, native memory, GPU or battery benchmarks. */
class OutdoorCapacityBoundaryTest {
    private val points=List(20_000) { i->GeoPoint(44.0+i*.00027,6.0,if(i%7==0)null else 1000.0+(i%20)) }
    private fun route()=RunningRoute("SYNTHETIC-long","SYNTHETIC long",points.first(),points,
        points.zipWithNext().sumOf { RouteMath.distance(it.first,it.second) },null,null,
        mode=RunMode.TRAIL,computedAt=1,closed=false,shape=RouteShape.ORDERED,imported=true,
        waypoints=List(16) { i->RouteWaypoint("SYNTHETIC-stop-$i","SYNTHETIC",points[(i+1)*1249]) })

    @Test fun longRouteWithSixteenStopsRetainsTheRealNextStopAndDistance() {
        val route=route();val now=1_000_000_000L;val start=System.nanoTime()
        val result=OutdoorProgress.calculate(route,OutdoorLocationFix(points[9700],2.0,now),now,OutdoorLocationPermission.PRECISE)
        assertTrue(result.reliable);assertEquals("SYNTHETIC-stop-7",result.nextWaypoint!!.id)
        assertEquals(route.distanceM,result.routeDistanceM!!,.001)
        assertEquals(route.distanceM,result.progressM!!+result.remainingM!!,.001)
        println("OUTDOOR_CASE long-route points=20000 stops=16 elapsed_ms=${(System.nanoTime()-start)/1_000_000.0}")
    }
    @Test fun denseProfileNeverCountsPairsAcrossMissingAltitude() {
        val start=System.nanoTime();val result=RouteProfile.slopes(points)
        val known=points.zipWithNext().filter { it.first.elevation!=null && it.second.elevation!=null }
        assertEquals(known.size,result.pairs)
        assertEquals(known.sumOf { RouteMath.distance(it.first,it.second) },result.coveredM,.001)
        assertTrue(result.coveredM<route().distanceM)
        println("OUTDOOR_CASE dense-profile points=20000 known_pairs=${result.pairs} elapsed_ms=${(System.nanoTime()-start)/1_000_000.0}")
    }
    @Test fun maximumPointGpxRoundTripRetainsGapsAndMissingAltitudeWithoutActivityTimes() {
        val route=route().copy(segments=points.chunked(10_000),waypoints=emptyList())
        val start=System.nanoTime();val gpx=RouteMath.gpx(route)
        assertFalse(gpx.contains("<time>"));assertTrue(gpx.toByteArray().size<GpxImport.MAX_BYTES)
        val imported=GpxImport.parse(gpx.toByteArray(),123).single()
        assertEquals(route.segments.map { it.size },imported.segments.map { it.size })
        route.points.zip(imported.points).forEach { (a,b)->
            assertEquals(a.lat,b.lat,1e-10);assertEquals(a.lon,b.lon,1e-10);assertEquals(a.elevation,b.elevation)
        }
        assertNull(imported.ascentM)
        println("OUTDOOR_CASE gpx points=20000 bytes=${gpx.toByteArray().size} elapsed_ms=${(System.nanoTime()-start)/1_000_000.0}")
    }
}
