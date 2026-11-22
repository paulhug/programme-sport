package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.SampleUse
import org.junit.Assert.*
import org.junit.Test

/** Real programme controller and retained source counters. No clock, GPS or activity is synthesized by the controller. */
class OutdoorProgramTemporalContinuityTest {
    private fun timed()=Plan("same-plan","Course","run",listOf(Step("run","run",Block.MAIN,1,seconds=60,rest=0,
        instruction="Course",purpose="Source temporelle")))
    private fun distance()=timed().copy(steps=timed().steps.map {it.copy(seconds=null,distanceM=1000.0)})
    @Test fun alreadySeenFixCannotReanchorAndCreditEarlierTimeAfterPause() {
        val controller=OutdoorProgramPaceController();controller.start(timed(),"outing","session")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(11000,30.0,SampleUse.ACCEPTED,"outing")
        assertEquals(10000L,controller.state.value.elapsedMs)
        controller.hold()
        controller.onFix(5000,10.0,SampleUse.ACCEPTED,"outing") // already before the admitted11s frontier
        controller.onFix(12000,32.0,SampleUse.ACCEPTED,"outing")
        assertEquals(10000L,controller.state.value.elapsedMs)
        controller.onFix(15000,40.0,SampleUse.ACCEPTED,"outing")
        assertEquals(13000L,controller.state.value.elapsedMs)
    }
    @Test fun alreadySeenDistanceCannotBeCreditedAgainAfterAnAnchorBreak() {
        val controller=OutdoorProgramPaceController();controller.start(distance(),"outing","session")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(11000,100.0,SampleUse.ACCEPTED,"outing")
        controller.hold()
        controller.onFix(5000,40.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(12000,105.0,SampleUse.ACCEPTED,"outing")
        assertEquals(100.0,controller.state.value.measuredM,0.0)
        controller.onFix(15000,110.0,SampleUse.ACCEPTED,"outing")
        assertEquals(105.0,controller.state.value.measuredM,0.0)
    }
    @Test fun staleRejectedFixCannotBreakCurrentReliableAnchors() {
        val controller=OutdoorProgramPaceController();controller.start(timed(),"outing")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(11000,30.0,SampleUse.ACCEPTED,"outing")
        val before=controller.state.value
        controller.onFix(5000,9999.0,SampleUse.LOW_ACCURACY,"outing")
        assertEquals(before,controller.state.value)
        controller.onFix(14000,40.0,SampleUse.ACCEPTED,"outing")
        assertEquals(13000L,controller.state.value.elapsedMs)
    }
    @Test fun fixesSeenDuringRevisionCannotBecomeANewDistanceAnchorAfterConfirmation() {
        val controller=OutdoorProgramPaceController();val original=distance()
        controller.start(original,"outing","session")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(11000,100.0,SampleUse.ACCEPTED,"outing")
        val changed=original.copy(steps=original.steps.map {it.copy(paceLow=300,paceHigh=310)})
        assertTrue(controller.observe(changed,"session"))
        controller.onFix(21000,160.0,SampleUse.ACCEPTED,"outing")
        val offer=controller.state.value.pendingRevision!!;assertTrue(offer.canApply)
        controller.acceptRevision(offer)
        controller.onFix(21000,160.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(24000,170.0,SampleUse.ACCEPTED,"outing")
        assertEquals(100.0,controller.state.value.measuredM,0.0)
        controller.onFix(27000,180.0,SampleUse.ACCEPTED,"outing")
        assertEquals(110.0,controller.state.value.measuredM,0.0)
    }
    @Test fun restartingBlocksOnSameOutingCannotReuseAnAlreadyObservedFixFromTheEarlierSourceSession() {
        val controller=OutdoorProgramPaceController();controller.start(timed(),"outing","session-a")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(11000,30.0,SampleUse.ACCEPTED,"outing")
        controller.stop();controller.start(timed(),"outing","session-b")
        controller.onFix(5000,10.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(12000,32.0,SampleUse.ACCEPTED,"outing")
        assertEquals(0L,controller.state.value.elapsedMs)
        assertEquals("session-b",controller.state.value.sourceSessionId)
        controller.onFix(15000,40.0,SampleUse.ACCEPTED,"outing")
        assertEquals(3000L,controller.state.value.elapsedMs)
    }
    @Test fun aDifferentOutingHasItsOwnTimeFrontierAndOldFinishDoesNotGrantAnyResults() {
        val controller=OutdoorProgramPaceController();controller.start(distance(),"outing-a","session-a")
        controller.onFix(100000,0.0,SampleUse.ACCEPTED,"outing-a")
        controller.onFix(110000,100.0,SampleUse.ACCEPTED,"outing-a")
        controller.stop();controller.start(distance(),"outing-b","session-b")
        controller.onFix(1000,0.0,SampleUse.ACCEPTED,"outing-b")
        controller.onFix(11000,100.0,SampleUse.ACCEPTED,"outing-b")
        assertEquals(100.0,controller.state.value.measuredM,0.0)
        assertFalse(controller.state.value.finished)
        assertNull(controller.lastReading.value)
    }
}
