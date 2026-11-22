package com.programmesport.nav

import com.programmesport.*
import com.programmesport.map.RouteIndex
import org.junit.Assert.*
import org.junit.Test

/** Public straight synthetic path and exact timestamps; no field/GPS accuracy claim. */
class LiveGuidanceTemporalEvidenceTest {
    private fun route():RunningRoute {
        val points=listOf(GeoPoint(44.0,6.0),GeoPoint(44.0+2000.0/111_195.0,6.0))
        return RunningRoute("temporal","Synthetic temporal",points.first(),points,2000.0,null,null,mode=RunMode.ROAD,computedAt=0)
    }
    private fun at(route:RunningRoute,metres:Double,time:Long,accuracy:Double=5.0):LiveGuidance.Fix {
        val point=RouteIndex(route).pointAt(metres)!!.point
        return LiveGuidance.Fix(point.lat,point.lon,time,accuracy)
    }
    private fun begun(route:RunningRoute)=LiveGuidance(route).apply {feed(at(route,0.0,1000));feed(at(route,9.0,4000))}
    private fun assertBrokenInterval(bad:(RunningRoute)->LiveGuidance.Fix,alert:LiveGuidance.Alert) {
        val route=route();val live=begun(route);val before=live.motion()
        val ignored=live.feed(bad(route))
        assertTrue(alert in ignored.alerts)
        assertEquals(before.movingMs,ignored.motion.movingMs)
        assertEquals(before.movingM,ignored.movingM,0.0)
        val returned=live.feed(at(route,27.0,10000))
        assertEquals("Rejected position must break measured time",before.movingMs,returned.motion.movingMs)
        assertEquals(before.movingM,returned.movingM,0.0)
        assertTrue(returned.motion.recoveredUnmeasuredM in 17.9..18.1)
        val continued=live.feed(at(route,36.0,13000))
        assertEquals(before.movingMs+3000,continued.motion.movingMs)
        assertEquals(before.movingM+9.0,continued.movingM,.02)
    }
    @Test fun lowAccuracyFixCannotBridgeItsRejectedIntervalIntoMeasuredMotion() =
        assertBrokenInterval({at(it,18.0,7000,500.0)},LiveGuidance.Alert.FIX_IGNORED_LOW_ACCURACY)

    @Test fun invalidCoordinateCannotBridgeItsRejectedIntervalIntoMeasuredMotion() =
        assertBrokenInterval({at(it,18.0,7000).copy(lat=Double.NaN)},LiveGuidance.Alert.FIX_IGNORED_INVALID)

    @Test fun negativeAccuracyIsInvalidEvidenceRatherThanAMorePrecisePosition() =
        assertBrokenInterval({at(it,18.0,7000,-1.0)},LiveGuidance.Alert.FIX_IGNORED_LOW_ACCURACY)

    @Test fun duplicatedTimestampDoesNotAlterTheMotionReadingOrItsAnchor() {
        val motion=GuidanceMotion(30.0)
        motion.onFix(0,0.0,true,false,false);motion.onFix(3000,9.0,true,false,false)
        val before=motion.reading()
        repeat(4){motion.onFix(3000,900.0,true,false,false)}
        assertEquals(before,motion.reading())
        motion.onFix(6000,18.0,true,false,false)
        assertEquals(6000L,motion.movingMs);assertEquals(18.0,motion.movingM,0.0)
    }
    @Test fun outOfOrderTimestampCannotRebaseTheGapClockAndDiscardSubsequentRealMotion() {
        val motion=GuidanceMotion(30.0)
        motion.onFix(0,0.0,true,false,false);motion.onFix(30000,90.0,true,false,false)
        val before=motion.reading()
        motion.onFix(0,0.0,true,false,false)
        assertEquals(before,motion.reading())
        motion.onFix(33000,99.0,true,false,false)
        assertEquals(0,motion.gapCount);assertEquals(33000L,motion.movingMs);assertEquals(99.0,motion.movingM,0.0)
    }
    @Test fun absentOrNonFiniteProjectionDoesNotBecomeZeroOrBridgeTheNextInterval() {
        listOf<Double?>(null,Double.NaN,Double.POSITIVE_INFINITY).forEach {missing ->
            val motion=GuidanceMotion(30.0)
            motion.onFix(0,0.0,true,false,false);motion.onFix(3000,9.0,true,false,false)
            motion.onFix(6000,missing,true,false,false)
            motion.onFix(9000,27.0,true,false,false)
            assertEquals(3000L,motion.movingMs);assertEquals(9.0,motion.movingM,0.0)
            assertEquals(18.0,motion.recoveredUnmeasuredM,0.0)
            motion.onFix(12000,36.0,true,false,false)
            assertEquals(6000L,motion.movingMs);assertEquals(18.0,motion.movingM,0.0)
        }
    }
    @Test fun duplicateAndOldDestinationFixesCannotDeclareArrivalOrCreditMovement() {
        val route=route();val live=begun(route);val before=live.snapshot()
        listOf(4000L,3999L,1000L).forEach {time ->
            val ignored=live.feed(at(route,RouteIndex(route).lengthM,time))
            assertTrue(LiveGuidance.Alert.FIX_IGNORED_TIME in ignored.alerts)
            assertFalse(LiveGuidance.Alert.FINISHED in ignored.alerts)
            assertEquals(before.alongM,ignored.alongM)
            assertEquals(before.movingM,ignored.movingM,0.0)
            assertNotEquals(LiveGuidance.State.FINISHED,ignored.state)
        }
        val next=live.feed(at(route,18.0,7000))
        assertEquals(before.movingMs+3000,next.motion.movingMs)
        assertEquals(before.movingM+9.0,next.movingM,.02)
    }
    @Test fun staleInvalidPositionCannotInterruptTheCurrentAcquisition() {
        val route=route();val live=begun(route);val before=live.motion()
        val old=live.feed(at(route,18.0,1000).copy(lat=Double.NaN))
        assertTrue(LiveGuidance.Alert.FIX_IGNORED_INVALID in old.alerts)
        assertEquals(before,live.motion())
        val next=live.feed(at(route,18.0,7000))
        assertEquals(before.movingMs+3000,next.motion.movingMs)
        assertEquals(before.movingM+9.0,next.movingM,.02)
    }
}
