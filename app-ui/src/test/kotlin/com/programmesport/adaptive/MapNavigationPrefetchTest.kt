package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.map.VectorBasemapSource
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic planning/execution: no socket, GPS provider, MapLibre native or physical timing. */
class MapNavigationPrefetchTest {
    private val point=GeoPoint(44.6,6.7)
    @Test fun anOldCompleteFrameCannotAuthorizePrefetchAfterMovingToANewViewport() {
        var readiness=MapNavigationReadiness().frame(true)
        assertTrue(readiness.ready)
        val oldEpoch=readiness.epoch
        readiness=readiness.move()
        assertFalse(readiness.ready);assertEquals(oldEpoch+1,readiness.epoch)
        readiness=readiness.frame(true) // Frames while the camera moves do not grant readiness.
        assertFalse(readiness.ready)
        readiness=readiness.idle()
        assertFalse(readiness.ready)
        readiness=readiness.frame(false)
        assertFalse(readiness.ready)
        readiness=readiness.frame(true)
        assertTrue(readiness.ready)
        assertFalse(readiness.reset().ready)
    }
    @Test fun positionAndZoomNeighboursPrecedeABoundedDeduplicatedCorridor() {
        val route=listOf(List(20_000) {GeoPoint(44.7+it*.00001,6.7)})
        val start=System.nanoTime()
        val plan=MapNavigationPrefetch.plan(point,13.0,route)
        println("SYNTHETIC navigation 20k points planNs=${System.nanoTime()-start} tiles=${plan.tiles.size} inspected=${plan.inspectedRoutePoints}")
        assertTrue(plan.tiles.size<=64);assertTrue(plan.inspectedRoutePoints<=256)
        assertEquals(plan.tiles.size,plan.tiles.distinct().size)
        assertEquals(13,plan.tiles.first().z)
        assertTrue(plan.tiles.any {it.z==12});assertTrue(plan.tiles.any {it.z==14})
        plan.tiles.forEach {assertNotNull(VectorBasemapSource.resource(it.url))}
        assertEquals(plan.tiles.take(27),MapNavigationPrefetch.plan(point,13.0,emptyList()).tiles)
    }
    @Test fun separateRouteSectionsNeverCreateAnInventedConnectingCorridor() {
        val first=GeoPoint(44.6,6.7);val second=GeoPoint(48.8,2.3)
        val plan=MapNavigationPrefetch.plan(null,12.0,listOf(listOf(first),listOf(second)))
        assertTrue(plan.tiles.size<10)
        assertEquals(2,plan.inspectedRoutePoints)
        assertTrue(plan.tiles.all {it.z==12})
    }
    @Test fun requestsAndBytesStayWithinTheLifetimeBudgetAcrossRepeatedPlans()=runBlocking {
        val plan=MapNavigationPrefetch.plan(point,13.0,emptyList())
        val budget=MapNavigationPrefetch.Budget(limitBytes=4L*1024*1024,limitRequests=64)
        val calls=mutableListOf<MapNavigationPrefetch.Tile>()
        repeat(3) {MapNavigationPrefetch.run(plan,budget,{true}) {calls+=it;2*1024*1024}}
        assertEquals(2,calls.size);assertEquals(2,budget.requests)
        assertEquals(4L*1024*1024,budget.chargedBytes)
        assertEquals(plan.tiles.take(2),calls)
    }
    @Test fun smallResponsesStillRespectTheRequestLimitAndFailuresRetainReservation()=runBlocking {
        val plan=MapNavigationPrefetch.plan(point,13.0,emptyList())
        val budget=MapNavigationPrefetch.Budget(limitBytes=8L*1024*1024,limitRequests=3)
        var calls=0
        MapNavigationPrefetch.run(plan,budget,{true}) {calls++;if(calls==1)throw java.io.IOException("SYNTHETIC");100}
        assertEquals(3,calls);assertEquals(2L*1024*1024+200,budget.chargedBytes)
    }
    @Test fun cancellationAndLossOfAdmissionCannotStartAnotherRequest()=runBlocking {
        val plan=MapNavigationPrefetch.plan(point,13.0,emptyList())
        val entered=CompletableDeferred<Unit>();var calls=0
        val budget=MapNavigationPrefetch.Budget()
        val job=launch {MapNavigationPrefetch.run(plan,budget,{true}) {calls++;entered.complete(Unit);awaitCancellation()}}
        entered.await();job.cancelAndJoin()
        assertEquals(1,calls);assertEquals(2L*1024*1024,budget.chargedBytes)
        var allowed=true
        MapNavigationPrefetch.run(plan,MapNavigationPrefetch.Budget(),{allowed}) {calls++;allowed=false;100}
        assertEquals(2,calls)
    }
}
