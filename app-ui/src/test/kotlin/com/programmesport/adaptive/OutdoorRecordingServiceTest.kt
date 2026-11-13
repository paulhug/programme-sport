package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.*
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.time.Duration
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

class RecordingTestApplication:TestSportApplication() {
    private val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    fun recordingNow() = java.time.Instant.ofEpochMilli(1_800_000_000_000L + SystemClock.elapsedRealtime())
    override fun createOutdoorRecordingRuntime()=OutdoorRecordingRuntime(createOutingStore(),::recordingNow)
    var rejectWrites=false
    override fun createOutingStore():OutingStore {
        val encrypted=EncryptedOutingPersistence(java.io.File(noBackupFilesDir,"recording-tests")){key}
        return OutingStore(object:OutingPersistence by encrypted {
            override fun append(id:String,line:String) {if(rejectWrites) error("Synthetic storage failure");encrypted.append(id,line)}
        })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorRecordingServiceTest {
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun pump(until:()->Boolean) {
        val end=System.nanoTime()+10_000_000_000L
        while(!until() && System.nanoTime()<end) {shadowOf(Looper.getMainLooper()).idle();Thread.sleep(5)}
        assertTrue(app.outdoorRecording.state.value.toString(),until())
    }
    private fun startIntent()=Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.START).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket())
        .putExtra("consent",true).putExtra("kind","WALK").putExtra("title","Test fournisseur Android").putExtra("plannedM",15000.0)
    @Test fun realAndroidProviderFeedsServicePauseRemovesItAndStopDuringPauseKeepsOnlyMeasuredDistance() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val lm=app.getSystemService(LocationManager::class.java);val gps=shadowOf(lm)
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true);gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=ctrl.get()
        try {
            assertEquals(android.app.Service.START_NOT_STICKY,service.onStartCommand(startIntent(),0,1))
            pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty()}
            assertNotNull(shadowOf(service).lastForegroundNotification)
            fun emit(lat:Double,age:Long=0,accuracy:Float=4f) {
                gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {latitude=lat;longitude=6.0;this.accuracy=accuracy;time=app.recordingNow().toEpochMilli()-age;elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()-age*1_000_000})
            }
            // A real provider's cached observation is ignored, not promoted to live.
            emit(45.0,120_000);shadowOf(Looper.getMainLooper()).idle();assertEquals(0,app.outdoorRecording.state.value.samples)
            emit(45.0);pump {app.outdoorRecording.state.value.samples==1}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            emit(45.0001);pump {app.outdoorRecording.state.value.samples==2}
            val precise=gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            // Keep the last provider cache strictly before the replacement acquisition epoch.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            val retired=Location("gps").apply {latitude=46.0;longitude=7.0;accuracy=3f;time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()}
            precise.onLocationChanged(retired)
            assertEquals(2,app.outdoorRecording.state.value.samples)
            pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).let {it.size==1 && it.single()!==precise}}
            val approximate=gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
            assertNotSame(precise,approximate)
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            approximate.onLocationChanged(retired)
            assertEquals(2,app.outdoorRecording.state.value.samples)
            pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).let {it.size==1 && it.single()!==approximate}}
            assertEquals(1,gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).size)
            precise.onProviderDisabled(LocationManager.GPS_PROVIDER) // retired callbacks cannot replace current notice
            service.onStartCommand(Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.PAUSE).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket()).putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id),0,2)
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.PAUSED}
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            val measured=app.outdoorRecording.state.value.report!!.distanceM
            service.onStartCommand(Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.STOP).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket()).putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id),0,3)
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.FINISHED}
            assertEquals(measured,app.outdoorRecording.state.value.report!!.distanceM,.001)
            assertTrue(measured in 10.0..13.0);assertEquals(15000.0,app.outdoorRecording.state.value.metadata!!.plannedM!!,.001)
        } finally {ctrl.destroy()}
    }
    @Test fun storageFailureStopsAcquisitionAndNeverClaimsTheUncommittedPointWasSaved() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java));gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            ctrl.get().onStartCommand(startIntent(),0,1);pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty()}
            app.rejectWrites=true
            gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {
                latitude=45.0;longitude=6.0;accuracy=4f;time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
            })
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED &&
                gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()}
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            assertEquals(0,app.outdoorRecording.state.value.samples)
            app.rejectWrites=false
            assertTrue(app.outdoorRecording.store.readJournal(app.outdoorRecording.state.value.metadata!!.id).isEmpty())
        } finally {app.rejectWrites=false;ctrl.destroy()}
    }
    @Test fun activityRecreationDoesNotOwnTheProviderButServiceDestructionInterruptsIt() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java));gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val activity=Robolectric.buildActivity(android.app.Activity::class.java).create().start().resume()
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        ctrl.get().onStartCommand(startIntent(),0,1)
        pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty()}
        val id=app.outdoorRecording.state.value.metadata!!.id
        val subscriptions=gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).toList()
        activity.pause().stop().destroy()
        val recreated=Robolectric.buildActivity(android.app.Activity::class.java).create().start().resume()
        assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
        assertEquals(id,app.outdoorRecording.state.value.metadata!!.id)
        assertEquals(subscriptions,gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER))
        ctrl.destroy()
        pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED}
        assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        recreated.pause().stop().destroy()
    }
    @Test fun permissionRefusalNeverSubscribesAndRevocationRemovesAnExistingSubscription() {
        val lm=app.getSystemService(LocationManager::class.java);val gps=shadowOf(lm)
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val denied=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        denied.get().onStartCommand(startIntent(),0,1)
        assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty());assertTrue(app.outdoorRecording.store.ids().isEmpty());denied.destroy()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            ctrl.get().onStartCommand(startIntent(),0,2);pump {gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty()}
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED &&
                gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()}
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        } finally {ctrl.destroy()}
    }
}
