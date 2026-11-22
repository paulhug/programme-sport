package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.*
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.*
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Real Service/LocationManager API dispatch, synthetic positions and journal. No physical location qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=AcquisitionEpochTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorProviderContinuityJourneyTest {
    private val app get()=ApplicationProvider.getApplicationContext<AcquisitionEpochTestApplication>()
    private fun pump(label:String,done:()->Boolean) {
        val end=System.nanoTime()+10_000_000_000L
        while(!done() && System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();Thread.yield()}
        assertTrue("$label: phase=${app.outdoorRecording.state.value.phase}, attached=${app.outdoorRecording.serviceAttached}, message=${app.outdoorRecording.state.value.message}",done())
    }
    private fun command(action:String)=Intent(app,OutdoorRecordingService::class.java).setAction(action)
        .putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket())
        .putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id)
        .putExtra("consent",true).putExtra("kind","RUN").putExtra("title","Synthetic producer restart")
    private fun fix(lat:Double)=Location(LocationManager.GPS_PROVIDER).apply {
        latitude=lat;longitude=6.0;accuracy=4f
        time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
    }
    @Test fun disabledProviderAndPermissionLossCutTheRealTraceWhileOldCallbacksCannotReachTheNextOuting() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get()
        val runtime=app.outdoorRecording
        // The single-shot current-location request has a separate temporary Android listener.
        fun continuousListeners() = gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).filter {
            it === service.javaClass.getDeclaredField("listener").apply { isAccessible=true }.get(service)
        }
        try {
            service.onStartCommand(command(OutdoorRecordingService.START),0,1)
            pump("the real provider is registered"){continuousListeners().size==1}
            val old=continuousListeners().single()
            old.onLocationChanged(fix(45.0));pump("first real callback committed"){runtime.state.value.samples==1}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            old.onLocationChanged(fix(45.0001));pump("second real callback committed"){runtime.state.value.samples==2}
            val before=runtime.state.value.report!!
            gps.setProviderEnabled(LocationManager.GPS_PROVIDER,false)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            pump("provider loss is shown without completing the outing"){runtime.position.value.fix==null && runtime.state.value.incomplete}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
            gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            pump("a distinct producer is registered"){continuousListeners().let {it.size==1 && it.single()!==old}}
            val next=continuousListeners().single()
            old.onLocationChanged(fix(46.0))
            next.onLocationChanged(fix(45.0005));pump("new source anchors its first position"){runtime.state.value.samples==3}
            assertEquals(before.distanceM,runtime.state.value.report!!.distanceM,0.0)
            assertEquals(before.movingMs,runtime.state.value.report!!.movingMs)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            next.onLocationChanged(fix(45.0006));pump("new source measures its own pair"){runtime.state.value.samples==4}
            assertTrue(runtime.state.value.report!!.distanceM-before.distanceM in 10.0..13.0)
            val id=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
            val raw=runtime.store.loadRecording(id)!!
            assertEquals(listOf(2,2),MeasuredTrace.legs(raw.samples,runtime.store.readMarks(id)).map{it.size})
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            pump("permission loss interrupts and removes acquisition"){runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED && gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()}
            runBlocking {runtime.finishWithTicket(ticket,id)} // no map, provider or permission is needed for canonical STOP
            assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
            assertEquals(4,runtime.store.loadRecording(id)!!.samples.size)
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            service.onStartCommand(command(OutdoorRecordingService.START),0,2)
            pump("same service owns a new explicit outing"){runtime.state.value.metadata?.id!=id && runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && continuousListeners().size==1}
            val newId=runtime.state.value.metadata!!.id
            old.onProviderDisabled(LocationManager.GPS_PROVIDER);next.onLocationChanged(fix(47.0))
            val current=continuousListeners().single()
            current.onLocationChanged(fix(45.1));pump("only new producer commits"){runtime.state.value.samples==1}
            assertEquals(newId,runtime.state.value.metadata!!.id)
            assertEquals(45.1,runtime.position.value.fix!!.point.lat,0.0)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        } finally {controller.destroy()}
    }
}
