package com.programmesport.adaptive

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import com.programmesport.OutdoorLocationPermission
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36], application=TestSportApplication::class)
class OutdoorAcquisitionReliabilityTest {
    @Test fun actualControllerExplainsRejectionsWithoutChangingSelectionOrKeepingCoordinates() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        var now = 200_000_000_000L
        val controller = OutdoorLocationController(app, {now}, {_,_,_->}, null)
        fun fix(at:Long=now, accuracy:Float=4f, latitude:Double=45.0) = Location(LocationManager.GPS_PROVIDER).apply {
            this.latitude=latitude; longitude=6.0; this.accuracy=accuracy; elapsedRealtimeNanos=at; time=1000L
        }
        try {
            controller.setSession(true,true)
            controller.acquisitionProbe.begin()
            val callback=shadowOf(manager).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            callback.onLocationChanged(fix(at=now-31_000_000_000L))
            callback.onLocationChanged(fix(at=now+1))
            callback.onLocationChanged(fix(latitude=Double.NaN))
            val first=fix()
            callback.onLocationChanged(first)
            callback.onLocationChanged(first)
            callback.onLocationChanged(fix(at=now-1,accuracy=2f))
            callback.onLocationChanged(fix(accuracy=5f))
            now+=1_000_000_000L
            callback.onLocationChanged(fix(accuracy=200f))
            assertEquals(4.0,controller.state.value.fix!!.accuracyM!!,0.0)
            callback.onLocationChanged(fix(accuracy=2f))
            assertEquals(2.0,controller.state.value.fix!!.accuracyM!!,0.0)
            val snapshot=controller.acquisitionProbe.snapshot()!!
            assertEquals(2L,snapshot.accepted);assertEquals(7L,snapshot.rejected)
            assertEquals(8,snapshot.selectionReasons.size)
            assertEquals(2L,snapshot.selectionReasons[OutdoorFixSelectionReason.ACCEPTED])
            assertEquals(0L,snapshot.measurementAgeAtReceiptMs)
            assertEquals(0L,snapshot.publicationDelayMs)
            assertEquals("OutdoorAcquisitionSnapshot(REDACTED)",snapshot.toString())
            controller.setSession(false,false)
            callback.onLocationChanged(fix())
            assertNull(controller.acquisitionProbe.snapshot())
        } finally {controller.close()}
    }
    @Test fun callbackPublicationAndMeasurementAgeRemainSeparateAndOptInOnly() {
        var now=100_000_000_000L
        val probe=OutdoorLocationAcquisitionProbe({now}) {
            OutdoorAcquisitionContext(listOf(LocationManager.GPS_PROVIDER),OutdoorLocationPermission.PRECISE,90_000_000_000L)
        }
        probe.observation(true,OutdoorFixSelectionReason.ACCEPTED,900L)
        assertNull(probe.snapshot())
        probe.begin(); now+=100_000_000L
        probe.observation(false,OutdoorFixSelectionReason.STALE,31_000L)
        now+=200_000_000L
        val receivedAt=now
        probe.observation(true,OutdoorFixSelectionReason.ACCEPTED,900L)
        now+=20_000_000L;probe.published(receivedAt)
        val snap=probe.snapshot()!!
        assertEquals(100L,snap.firstCallbackMs);assertEquals(300L,snap.firstAcceptedMs)
        assertEquals(20L,snap.publicationDelayMs);assertEquals(900L,snap.measurementAgeAtReceiptMs)
        assertEquals(10_000L,snap.requestAgeAtOpenMs)
        probe.end();assertNull(probe.snapshot())
        probe.begin();assertTrue(probe.snapshot()!!.selectionReasons.isEmpty())
        assertNull(probe.snapshot()!!.publicationDelayMs)
    }
}
