package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.outdoor.OfflineCoverage
import org.junit.Assert.assertEquals
import org.junit.Test

class OutdoorOfflineCoverage2027Test {
    @Test fun aPublishedPackageSurvivesFailedOrPendingReplacementButAPartialNeverBecomesReady() {
        val a=GeoPoint(45.0,6.0);val b=GeoPoint(45.001,6.0)
        val route=RunningRoute("fixture","SYNTHETIC",a,listOf(a,b),100.0,null,null,mode=RunMode.TRAIL,computedAt=1)
        val ready=OfflineMapManifest(route=route,bounds=MapBounds(44.9,5.9,45.1,6.1),marginM=100,
            pages=listOf(OfflineMapPageRef("a".repeat(32)+".omap","b".repeat(64),100,MapBounds(5.9,44.9,6.1,45.1),OfflineMapLayer.ROADS,1)),layerCounts=emptyMap(),downloadedAt=1,storedBytes=0)
        val state=OfflineRouteState(route=route,manifest=ready,verifiedPages=1)
        assertEquals(OfflineCoverage.FAILED,state.copy(verifiedPages=0).coverage2027())
        assertEquals(OfflineCoverage.FAILED,state.copy(integrityFailure=true).coverage2027())
        assertEquals(OfflineCoverage.CURRENT,state.coverage2027())
        assertEquals(OfflineCoverage.CURRENT,state.copy(busy=true).coverage2027())
        assertEquals(OfflineCoverage.CURRENT,state.copy(error="replacement interrupted").coverage2027())
        assertEquals(OfflineCoverage.OUTDATED,state.copy(route=route.copy(points=listOf(a,b.copy(lat=45.002)))).coverage2027())
        assertEquals(OfflineCoverage.NONE,state.copy(manifest=null).coverage2027())
        assertEquals(OfflineCoverage.DOWNLOADING,state.copy(manifest=null,busy=true).coverage2027())
        assertEquals(OfflineCoverage.FAILED,state.copy(manifest=null,error="invalid package").coverage2027())
    }
}
