package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class OutdoorRecordedPageBindingTest {
    private val meta=OutingMetadata("SYNTHETIC",OutdoorKind.WALK,"SYNTHETIC sortie",1L,plannedM=15000.0)
    private fun line(phase:OutdoorRecordingPhase2027)=OutingRecording.line(OutingRecordingInput2027(phase),100L,ZoneOffset.UTC)!!
    @Test fun aFreeRecordingHasAPageButNeverAnInventedDistanceProfileOrRemainingValue() {
        val s=outdoorRecordedScene(OutdoorInputs(null),null,meta,line(OutdoorRecordingPhase2027.RECORDING),null)
        assertEquals("Marche libre",s.titleFr)
        assertTrue(s.headlineFr.contains("données insuffisantes"))
        assertNull(s.doneFraction);assertNull(s.profile);assertNull(s.hereM)
        assertTrue(s.metrics.isEmpty())
        assertFalse(s.headlineFr.contains("0 m"))
    }
    @Test fun finishedFreeRecordingKeepsOnlyTheDistanceActuallyMeasured() {
        val s=outdoorRecordedScene(OutdoorInputs(null),null,meta,line(OutdoorRecordingPhase2027.FINISHED),42.0)
        assertEquals("42 m mesurés",s.headlineFr)
        assertFalse(s.headlineFr.contains("15"))
        assertNull(s.profile);assertNull(s.doneFraction)
    }
    @Test fun anUnrelatedSelectedRouteNeverBecomesTheRecordingsOwnRoute() {
        val p=GeoPoint(45.0,6.0)
        val selected=RunningRoute("OTHER","SYNTHETIC autre",p,listOf(p,p.copy(lat=45.01)),1000.0,null,null,mode=RunMode.EASY,computedAt=1)
        val actual=meta.copy(routeId="SYNTHETIC-original")
        val s=outdoorRecordedScene(OutdoorInputs(selected),null,actual,line(OutdoorRecordingPhase2027.RECORDING),null)
        assertTrue(s.titleFr.contains("parcours non ouvert"))
        assertTrue(s.detailFr!!.contains("n’est pas ouvert"))
        assertNull(s.profile);assertNull(s.doneFraction)
    }
    @Test fun followingWithoutRecordingStillHasItsOwnExplicitWarning() {
        val input=OutdoorInputs(null)
        assertEquals(OutdoorOuting.scene(input),outdoorRecordedScene(input,null,null,null,null))
        assertTrue(OutingRecording.commands(OutdoorRecordingPhase2027.FINISHED).isEmpty())
    }
}
