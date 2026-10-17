package com.programmesport

import com.programmesport.outing.OutdoorUse
import org.junit.Assert.*
import org.junit.Test

class OutdoorUse49ReadTest {
    @Test fun bikeDurationExplanationUsesDivision() {
        val readings=OutdoorUse.modes()
        assertTrue(readings.any {it.durationFr.contains("distance / vitesse")})
        assertFalse(readings.any {it.durationFr.contains("distance × vitesse")})
    }
    @Test fun segmentedPlanSumsReceivedReliefWithoutJoiningTheGapOrInventingTime() {
        val a=GeoPoint(45.0,6.0,100.0);val b=a.copy(lat=45.001,elevation=110.0)
        val c=a.copy(lat=46.0,elevation=500.0);val d=c.copy(lat=46.001,elevation=510.0)
        val parts=listOf(listOf(a,b),listOf(c,d))
        val distance=parts.sumOf {it.zipWithNext {x,y->RouteMath.distance(x,y)}.sum()}
        val route=RunningRoute("segments","Segments reçus",a,parts.flatten(),distance,null,null,mode=RunMode.TRAIL,computedAt=1,segments=parts)
        val read=OutdoorUse.plan(route)
        assertEquals(distance,read.distance.value!!,.001)
        assertEquals(20.0,read.ascent.value!!,.01)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE,read.duration.kind)
        assertNull(read.duration.value)
    }
    @Test fun incompleteElevationRemainsUnknownInsteadOfFillingTheGap() {
        val a=GeoPoint(45.0,6.0,100.0);val b=a.copy(lat=45.001,elevation=null)
        val route=RunningRoute("missing","Relief absent",a,listOf(a,b),111.0,null,null,mode=RunMode.TRAIL,computedAt=1)
        assertNull(OutdoorUse.plan(route).ascent.value)
        assertNull(OutdoorUse.plan(route).duration.value)
    }
}
