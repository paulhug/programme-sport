package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorPositionDiagnosticTest {
    @Test fun localMeasureSeparatesProviderProjectionCameraAndReferenceWithoutLeakingToString() {
        val point=GeoPoint(44.6702,6.774191);val now=100_000_000_000L
        val fix=OutdoorLocationFix(point,4.0,now-2_000_000_000L,"gps")
        val state=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,fix)
        val other=point.copy(lat=point.lat+.0018)
        val projection=NativePositionProjection(point,other,100.0,150.0,point,45.0,16.0)
        val measure=outdoorPositionMeasurement(state,now,projection,other,other)!!
        assertEquals(2000L,measure.ageMs);assertEquals(0.0,measure.markerDistanceM!!,.001)
        assertEquals(0.0,measure.projectionRoundTripM!!,.001)
        assertTrue(measure.referenceDistanceM!! in 195.0..205.0)
        assertFalse(measure.toString().contains("44."));assertFalse(projection.toString().contains("6.77"))
        assertEquals(4.0,measure.raw.accuracyM!!,0.0) // radius never overrides measured discrepancy
    }
    @Test fun theDiagnosticIsOfferedOnlyWhenLocationAndDeveloperModeAreBothOn() {
        assertFalse(positionDiagnosticOffered(false, false))
        assertFalse(positionDiagnosticOffered(true, false))
        assertFalse(positionDiagnosticOffered(false, true))
        assertTrue(positionDiagnosticOffered(true, true))
    }
    @Test fun expiredOrRevokedPositionCannotBecomeADiagnosticMeasurement() {
        val now=100_000_000_000L;val fix=OutdoorLocationFix(GeoPoint(44.0,6.0),4.0,1,"network")
        val stale=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,fix)
        assertNull(outdoorPositionMeasurement(stale,now,null,null,null))
        assertNull(outdoorPositionMeasurement(stale.copy(permission=OutdoorLocationPermission.NONE),now,null,null,null))
    }
}
