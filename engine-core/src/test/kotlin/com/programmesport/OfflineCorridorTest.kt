package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OfflineCorridorTest {
    private fun route(points:List<GeoPoint>,segments:List<List<GeoPoint>> = emptyList())=RunningRoute(
        "corridor","Synthetic",points.first(),points,points.zipWithNext().sumOf { RouteMath.distance(it.first,it.second) },
        null,null,mode=RunMode.EASY,computedAt=1,closed=false,imported=true,segments=segments)
    @Test fun twoHundredKilometresUseSmallSectionsWithoutChangingRoute() {
        val points=(0..200).map {GeoPoint(45.0,it/79.0)}
        val r=route(points);val boxes=OfflineMapGeometry.corridor(r,500)
        assertTrue(boxes.size in 30..80);assertEquals(points,r.points)
        assertTrue(points.all { p->boxes.any {it.contains(p)} })
        assertTrue(boxes.all {it.east-it.west<.15 && it.north-it.south<.02})
    }
    @Test fun sparseLongEdgeIsCoveredBetweenVertices() {
        val r=route(listOf(GeoPoint(45.0,0.0),GeoPoint(45.0,2.0)))
        val boxes=OfflineMapGeometry.corridor(r,500)
        assertTrue((0..200).all {i->boxes.any {it.contains(GeoPoint(45.0,i/100.0))}})
    }
    @Test fun bendDoesNotDownloadTheInteriorOfTheEnvelope() {
        val r=route(listOf(GeoPoint(45.0,0.0),GeoPoint(45.0,.5),GeoPoint(45.5,.5)))
        val boxes=OfflineMapGeometry.corridor(r,500)
        val hole=MapBounds(.1,45.2,.2,45.3)
        assertTrue(OfflineMapGeometry.envelope(boxes).contains(hole))
        assertFalse(OfflineMapGeometry.covers(boxes,hole))
    }
    @Test fun gpxBreakIsNotCoveredAndDatelineNeverRequestsWorldBox() {
        val first=listOf(GeoPoint(45.0,0.0),GeoPoint(45.0,.01));val second=listOf(GeoPoint(45.0,.5),GeoPoint(45.0,.51))
        val boxes=OfflineMapGeometry.corridor(route(first+second,listOf(first,second)),500)
        assertFalse(boxes.any {it.contains(GeoPoint(45.0,.25))})
        val crossing=OfflineMapGeometry.corridor(route(listOf(GeoPoint(-16.8,179.99),GeoPoint(-16.8,-179.99))),500)
        assertTrue(crossing.size>=2);assertTrue(crossing.all {it.east-it.west<1})
    }
    @Test fun coverageUnionSupportsAdjacentSectionsButRejectsAnInteriorHole() {
        val box=MapBounds(0.0,0.0,3.0,3.0)
        assertTrue(OfflineMapGeometry.covers(listOf(MapBounds(0.0,0.0,1.0,3.0),MapBounds(1.0,0.0,3.0,3.0)),box))
        assertFalse(OfflineMapGeometry.covers(listOf(MapBounds(0.0,0.0,1.0,3.0),MapBounds(2.0,0.0,3.0,3.0),MapBounds(1.0,0.0,2.0,1.0),MapBounds(1.0,2.0,2.0,3.0)),box))
    }
    @Test fun excessiveNumberOfSectionsIsExplicitlyRefused() {
        val r=route(listOf(GeoPoint(0.0,0.0),GeoPoint(0.0,8.0)))
        assertThrows(IllegalArgumentException::class.java) {OfflineMapGeometry.corridor(r,500)}
    }
}
