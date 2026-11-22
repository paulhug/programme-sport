package com.programmesport.nav

import com.programmesport.*
import com.programmesport.outing.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class OutdoorFollowGeometryTest {
    /** Models an importer replacement precisely after the initial canonical geometry traversal. */
    private class Replaced(private val points:MutableList<GeoPoint>):AbstractList<GeoPoint>() {
        var armed=false
        private var reads=0
        override val size get()=points.size
        override fun get(index:Int):GeoPoint {
            val original=points[index]
            if(armed && ++reads==size) {points[1]=GeoPoint(44.02,6.01);armed=false}
            return original
        }
    }
    private fun route(points:List<GeoPoint>)=RunningRoute("same-id","Synthetic import",points.first(),points,
        0.0,null,null,mode=RunMode.ROAD,computedAt=0,segments=listOf(points),closed=false)

    @Test fun roadbookCannotBeAdmittedForTheListReadBeforeAnImporterReplacement() {
        val points=Replaced(mutableListOf(GeoPoint(44.0,6.0),GeoPoint(44.01,6.0),GeoPoint(44.015,6.0)))
        val source=route(points)
        val book=Roadbook.open(source,OutdoorKind.RUN)
        val sheet=RoadbookSheet.build(source,book,LocalDate.of(2026,11,13))
        points.armed=true
        assertNull(OutdoorFollow.open(source,sheet))
        assertNotEquals(sheet.routeKey,OfflineCoverage.geometryKey(source))
    }

    @Test fun liveWrapperAndSnapshotShareTheCapturedGeometryAfterCallerCorrections() {
        val points=mutableListOf(GeoPoint(44.0,6.0),GeoPoint(44.01,6.0),GeoPoint(44.015,6.0))
        val source=route(points)
        val book=Roadbook.open(source,OutdoorKind.RUN)
        val sheet=RoadbookSheet.build(source,book,LocalDate.of(2026,11,13))
        val follow=OutdoorFollow.open(source,sheet)!!
        points[1]=GeoPoint(44.02,6.01)
        assertEquals(sheet.routeKey,follow.routeKey)
        assertEquals(sheet.routeKey,follow.snapshot().guidance.routeKey)
        assertNotEquals(follow.routeKey,OfflineCoverage.geometryKey(source))
        assertNull(OutdoorFollow.open(source,sheet,follow.snapshot().guidance))
    }
}
