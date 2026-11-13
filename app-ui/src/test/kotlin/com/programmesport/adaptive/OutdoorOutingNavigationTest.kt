package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** Only read-only navigation/source predicates. No command, permission or measurement is restored. */
class OutdoorOutingNavigationTest {
    @Test fun confirmedFinishedSourceKeepsItsMeasuredTraceForItsActualReport() {
        assertEquals("recording-a",OutdoorOutingNavigation.measuredId("recording-a",false,true,true))
        assertEquals("recording-a",OutdoorOutingNavigation.measuredId("recording-a",true,false,false))
        assertNull(OutdoorOutingNavigation.measuredId("recording-a",false,true,false))
        assertNull(OutdoorOutingNavigation.measuredId(null,false,true,true))
    }
    @Test fun sameSourceFinishOpensItsReportButAnotherRecordingCannotReuseThatTransition() {
        assertEquals("recording-a",OutdoorOutingNavigation.completed("recording-a",true,"recording-a",true))
        assertNull(OutdoorOutingNavigation.completed("recording-a",true,"recording-b",true))
        assertNull(OutdoorOutingNavigation.completed("recording-a",false,"recording-a",true))
        assertNull(OutdoorOutingNavigation.completed(null,true,"recording-a",true))
    }
    @Test fun restoredReportWaitsForItsOwnMetadataWithoutRetargetingANewerOuting() {
        fun visible(current:String?,open:Boolean)=OutdoorOutingNavigation.visible(true,"recording-a","route-a",current,"route-a",open,false,false)
        assertFalse(visible(null,false))
        assertTrue(visible("recording-a",true))
        assertFalse(visible("recording-b",true))
        assertFalse(visible("recording-a",false))
    }
    @Test fun routeOnlyFollowNeverBecomesTheReportOrCommandsOfANewRecording() {
        assertTrue(OutdoorOutingNavigation.visible(true,null,"route-a",null,"route-a",false,false,true))
        assertFalse(OutdoorOutingNavigation.visible(true,null,"route-a","new-recording","route-a",true,true,true))
        assertFalse(OutdoorOutingNavigation.visible(true,null,"route-a",null,"different-route",false,false,true))
        assertFalse(OutdoorOutingNavigation.visible(false,null,"route-a",null,"route-a",false,false,true))
    }
}
