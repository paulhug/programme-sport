package com.programmesport.nav

import com.programmesport.*
import com.programmesport.map.RouteIndex
import com.programmesport.outing.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Deterministic public synthetic crossing/return fixes, not a field GPS trace. */
class LiveGuidanceAmbiguityTest {
    private fun point(x:Double,y:Double)=GeoPoint(44.0+y/111_195.0,6.0+x/(111_195.0*kotlin.math.cos(Math.toRadians(44.0))))
    private fun route(points:List<GeoPoint>,waypoints:List<RouteWaypoint> = emptyList())=RunningRoute("same-id","Synthetic ambiguity",
        points.first(),points,0.0,null,null,mode=RunMode.ROAD,computedAt=0,closed=false,waypoints=waypoints)
    private fun line()=route(listOf(point(0.0,0.0),point(1000.0,0.0)))
    private fun fix(point:GeoPoint,time:Long)=LiveGuidance.Fix(point.lat,point.lon,time,5.0)
    private fun snapshotAt(route:RunningRoute,distance:Double,time:Long=1_000)=LiveGuidance.Snapshot(
        LiveGuidance.routeKey(route),distance,LiveGuidance.State.ON_ROUTE,10_000,100.0,time,emptySet())

    @Test fun isolatedBackwardFixCannotMoveTheCursorOrCreditANewMotionInterval() {
        val r=line();val live=LiveGuidance.restore(r,snapshotAt(r,500.0))!!
        val before=live.snapshot()
        val returned=live.feed(fix(point(450.0,0.0),6_000))
        assertEquals(before.alongM,returned.alongM)
        assertEquals(before.movingM,returned.movingM,0.0)
        val normal=live.feed(fix(point(510.0,0.0),11_000))
        assertTrue(normal.alongM!! in 509.0..511.0)
        assertEquals(before.movingM,normal.movingM,0.0)
    }

    @Test fun crossingDoesNotChooseALaterPassageJustBecauseTheCurrentPassageIsSlightlyBehind() {
        val center=point(0.0,0.0);val corner=point(100.0,100.0)
        val r=route(listOf(point(-100.0,0.0),point(100.0,0.0),corner,center),
            listOf(RouteWaypoint("corner","Later corner",corner),RouteWaypoint("cross","Later crossing",center)))
        val sheet=RoadbookSheet.build(r,Roadbook.open(r,OutdoorKind.RUN),LocalDate.of(2026,11,13))
        val before=snapshotAt(r,110.0)
        val follow=OutdoorFollow.open(r,sheet,before)!!
        val candidates=RouteIndex(r).candidates(center,25.0)
        assertTrue(candidates.any {it.distanceM in 99.0..101.0})
        assertTrue(candidates.any {it.distanceM>400.0})
        val uncertain=follow.onFix(center.lat,center.lon,13_000,5.0)
        assertEquals(before.alongM,uncertain.update.alongM)
        assertEquals(before.movingM,uncertain.update.movingM,0.0)
        assertNotEquals(LiveGuidance.State.FINISHED,uncertain.update.state)
        assertFalse(LiveGuidance.Alert.FINISHED in uncertain.update.alerts)
        assertFalse(LiveGuidance.Alert.WAYPOINT_REACHED in uncertain.update.alerts)
        assertFalse(uncertain.hearing.cues.any {it.kind==CourseCues.Kind.WAYPOINT_REACHED})
        assertEquals(before.reachedWaypoints,follow.snapshot().guidance.reachedWaypoints)
        repeat(6) {i ->
            val still=follow.onFix(center.lat,center.lon,18_000L+12_000*i,5.0)
            assertTrue(still.update.alongM!! <= 110.0)
            assertEquals(before.movingM,still.update.movingM,0.0)
            assertNotEquals(LiveGuidance.State.FINISHED,still.update.state)
            assertFalse(LiveGuidance.Alert.WAYPOINT_REACHED in still.update.alerts)
        }
        repeat(8) {i ->
            val noise=point(if(i%2==0)-2.0 else 2.0,0.0)
            val still=follow.onFix(noise.lat,noise.lon,100_000L+12_000*i,5.0)
            assertTrue(still.update.alongM!! < 120.0)
            assertEquals(before.movingM,still.update.movingM,0.0)
            assertNotEquals(LiveGuidance.State.FINISHED,still.update.state)
        }
        val continued=follow.onFix(point(20.0,0.0).lat,point(20.0,0.0).lon,210_000,5.0)
        assertTrue(continued.update.alongM!! in 119.0..121.0)
    }

    @Test fun aRejectedBackwardProjectionNearTheDestinationCannotFinishUsingTheOldCursor() {
        val r=line();val live=LiveGuidance.restore(r,snapshotAt(r,980.0))!!
        val backward=live.feed(fix(point(965.0,0.0),6_000))
        assertEquals(980.0,backward.alongM!!,0.0)
        assertNotEquals(LiveGuidance.State.FINISHED,backward.state)
        assertFalse(LiveGuidance.Alert.FINISHED in backward.alerts)
    }

    @Test fun aRealBacktrackNeedsConsecutiveEvidenceAndPauseOrRejectedFixRetiresOldVotes() {
        val r=line();val live=LiveGuidance.restore(r,snapshotAt(r,500.0))!!
        live.feed(fix(point(450.0,0.0),6_000))
        live.feed(fix(point(451.0,0.0),11_000))
        live.hold()
        assertEquals(500.0,live.feed(fix(point(452.0,0.0),16_000)).alongM!!,0.0)
        live.feed(fix(point(451.0,0.0),21_000).copy(accuracyM=500.0))
        assertEquals(500.0,live.feed(fix(point(452.0,0.0),26_000)).alongM!!,0.0)
        assertEquals(500.0,live.feed(fix(point(453.0,0.0),31_000)).alongM!!,0.0)
        val confirmed=live.feed(fix(point(454.0,0.0),36_000))
        assertTrue(confirmed.alongM!! in 453.0..455.0)
        assertEquals(100.0,confirmed.movingM,0.0)
        assertTrue(LiveGuidance.Alert.REJOINED in confirmed.alerts)
    }
    @Test fun confirmedRelocationDoesNotDeclareTheUnobservedIntermediateWaypointReached() {
        val waypoint=point(1000.0,0.0)
        val r=route(listOf(point(0.0,0.0),point(2000.0,0.0)),listOf(RouteWaypoint("middle","Middle",waypoint)))
        val book=Roadbook.open(r,OutdoorKind.RUN).declare(Roadbook.Point("middle",Roadbook.Role.STAGE,
            "Middle",waypoint.lat,waypoint.lon))
        val sheet=RoadbookSheet.build(r,book,LocalDate.of(2026,11,13))
        val follow=OutdoorFollow.open(r,sheet,snapshotAt(r,200.0))!!
        val updates=(0..2).map {i->
            val p=point(1800.0+5*i,0.0)
            follow.onFix(p.lat,p.lon,13_000L+5_000*i,5.0)
        }
        val relocated=updates.last()
        assertTrue(LiveGuidance.Alert.REJOINED in relocated.update.alerts)
        assertTrue(relocated.update.alongM!! in 1809.0..1811.0)
        assertEquals(100.0,relocated.update.movingM,0.0)
        assertFalse(LiveGuidance.Alert.WAYPOINT_REACHED in relocated.update.alerts)
        assertFalse("Middle" in follow.snapshot().guidance.reachedWaypoints)
        assertEquals(RoadbookFollow.State.SKIPPED_UNCONFIRMED,relocated.roadbook.stages.single{it.id=="middle"}.state)
    }

    @Test fun stationaryOrAlternatingCrossingFixesCannotResolveAReacquisitionOrDeclareItsDestination() {
        val center=point(0.0,0.0)
        val r=route(listOf(point(-100.0,0.0),point(100.0,0.0),point(100.0,300.0),point(-100.0,300.0),center))
        val live=LiveGuidance.restore(r,snapshotAt(r,600.0))!!
        repeat(12) {i ->
            val p=if(i<6)center else point(if(i%2==0)-2.0 else 2.0,0.0)
            val uncertain=live.feed(fix(p,13_000L+12_000*i))
            assertEquals(600.0,uncertain.alongM!!,0.0)
            assertEquals(100.0,uncertain.movingM,0.0)
            assertFalse(LiveGuidance.Alert.REJOINED in uncertain.alerts)
            assertFalse(LiveGuidance.Alert.FINISHED in uncertain.alerts)
            assertNotEquals(LiveGuidance.State.FINISHED,uncertain.state)
        }
        // A point away from both crossing branches provides new geometric evidence.
        val unambiguous=point(-30.0,90.0)
        val returned=(0..2).map {i ->live.feed(fix(unambiguous,160_000L+5_000*i))}.last()
        assertTrue(returned.alongM!! > 800.0)
        assertEquals(100.0,returned.movingM,0.0)
    }

}
