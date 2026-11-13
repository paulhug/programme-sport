package com.programmesport.nav

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class LiveGuidanceGeometryTest {
    private class Counted(private val points:List<GeoPoint>):AbstractList<GeoPoint>() {
        var reads=0
        override val size get()=points.size
        override fun get(index:Int)=points[index].also {reads++}
    }
    private fun route(legs:List<List<GeoPoint>>)=RunningRoute("same-id","Synthetic geometry",legs.first().first(),
        legs.flatten(),0.0,null,null,mode=RunMode.ROAD,computedAt=0,segments=legs,closed=false,
        waypoints=listOf(RouteWaypoint("stop","Declared stop",legs.last().last())))

    @Test fun repeatedCheckpointsNeverTraverseTheCapturedTwentyThousandPointSourceAgain() {
        val points=Counted((0 until 20_000).map {GeoPoint(44.0+it*.00001,6.0)})
        val source=route(listOf(points))
        val expected=OfflineCoverage.geometryKey(source)
        val live=LiveGuidance(source)
        val initial=live.snapshot()
        points.reads=0
        repeat(300) {assertEquals(initial,live.snapshot())}
        assertEquals(expected,initial.routeKey)
        assertEquals("Checkpoint work must not grow with the source point count",0,points.reads)
        assertEquals(20_000,live.route.segments.single().size)
    }

    @Test fun importerListMutationCannotPutTheSnapshotKeyOutOfStepWithItsIndexOrManeuvers() {
        val first=mutableListOf(GeoPoint(44.0,6.0),GeoPoint(44.005,6.0),GeoPoint(44.01,6.0))
        val second=mutableListOf(GeoPoint(44.02,6.01),GeoPoint(44.025,6.01),GeoPoint(44.03,6.01))
        val legs=mutableListOf<List<GeoPoint>>(first,second)
        val waypoints=mutableListOf(RouteWaypoint("stop","Declared stop",second.last()))
        val source=route(legs).copy(waypoints=waypoints)
        val expected=LiveGuidance(source.copy(segments=legs.map{it.toList()},waypoints=waypoints.toList()))
        val live=LiveGuidance(source)
        val key=live.snapshot().routeKey
        first.clear();second[1]=GeoPoint(45.0,7.0);legs.removeAt(0);waypoints.clear()
        assertEquals(key,live.snapshot().routeKey)
        assertNotEquals(OfflineCoverage.geometryKey(source),key)
        assertEquals(expected.lengthM,live.lengthM,0.0)
        assertEquals(expected.maneuvers,live.maneuvers)
        assertEquals(2,live.route.segments.size)
        val fixes=listOf(
            LiveGuidance.Fix(44.0,6.0,1_000,5.0),LiveGuidance.Fix(44.0001,6.0,6_000,5.0),
            LiveGuidance.Fix(44.0002,6.0,11_000,500.0),LiveGuidance.Fix(44.0003,6.0,16_000,5.0))
        fixes.forEach {assertEquals(expected.feed(it),live.feed(it))}
        live.hold();expected.hold()
        assertEquals(expected.snapshot(),live.snapshot())
    }

    @Test fun changedGeometryWithTheSameIdGetsItsOwnKeyAndCannotRestoreAnOlderOwner() {
        val points=mutableListOf(GeoPoint(44.0,6.0),GeoPoint(44.01,6.0))
        val source=route(listOf(points))
        val original=LiveGuidance(source)
        val snapshot=original.snapshot()
        points[1]=GeoPoint(44.02,6.01)
        val replacement=LiveGuidance(source)
        assertNotEquals(snapshot.routeKey,replacement.snapshot().routeKey)
        assertEquals(OfflineCoverage.geometryKey(source),replacement.snapshot().routeKey)
        assertNull(LiveGuidance.restore(source,snapshot))
        assertNotNull(LiveGuidance.restore(original.route,snapshot))
        assertNotEquals(original.lengthM,replacement.lengthM,0.0)
    }

    @Test fun exposedGeometryCannotBeMutatedThroughAMutableListCast() {
        val live=LiveGuidance(route(listOf(listOf(GeoPoint(44.0,6.0),GeoPoint(44.01,6.0)))))
        val expected=live.snapshot()
        val attempts=listOf<()->Unit>(
            {(live.route.points as MutableList<GeoPoint>).clear()},
            {(live.route.segments as MutableList<List<GeoPoint>>).clear()},
            {(live.route.segments.single() as MutableList<GeoPoint>).clear()},
            {(live.route.waypoints as MutableList<RouteWaypoint>).clear()})
        attempts.forEach {mutate ->
            try {mutate();fail("Captured geometry must be immutable")}
            catch (_:UnsupportedOperationException) { /* real JDK unmodifiable list boundary */ }
        }
        assertEquals(expected,live.snapshot())
    }
}
