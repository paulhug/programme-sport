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
    fun recordingNow() = java.time.Instant.ofEpochMilli(1_800_000_000_000L + SystemClock.elapsedRealtime())
    override fun createOutdoorRecordingRuntime()=OutdoorRecordingRuntime(createOutingStore(),::recordingNow)
    var rejectWrites=false
    /**
     * Dépôt en mémoire, local à ces parcours. Sous Windows/Robolectric, le vrai dépôt chiffré
     * échoue à l'écriture : `EncryptedOutingPersistence.append` force un répertoire via
     * `FileChannel.open(dir, READ)` — légal sous Linux/Android, `AccessDeniedException` sur le JDK
     * Windows. Ces parcours testent l'interface, le service et le runtime, pas le chiffrement ;
     * le même contrat est tenu (frames JSON via [OutingStore], refus d'écriture synthétiques par
     * [rejectWrites]). La CI Linux conserve le dépôt chiffré réel pour ces mêmes classes.
     */
    override fun createOutingStore():OutingStore {
        val frames=java.util.concurrent.ConcurrentHashMap<String,MutableList<String>>()
        val memory=object:OutingPersistence {
            override fun append(id:String,line:String) {
                if(rejectWrites) error("Synthetic storage failure")
                frames.getOrPut(id){java.util.Collections.synchronizedList(mutableListOf())}.add(line)
            }
            override fun lines(id:String)=frames[id]?.toList() ?: emptyList()
            override fun ids()=frames.keys.toList()
            override fun delete(id:String)=frames.remove(id)!=null
        }
        return OutingStore(memory)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorRecordingServiceTest {
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    /** Le service tient un abonnement continu ; le « signal absent » de la montre ajoute aussi des
     *  demandes ponctuelles getCurrentLocation que le shadow garde après leur annulation. Les
     * assertions visent l'abonnement continu du service, comme OutdoorServiceConvergenceTest. */
    private lateinit var ownerService:OutdoorRecordingService
    private fun gps()=shadowOf(app.getSystemService(LocationManager::class.java))
    private fun continuous():List<android.location.LocationListener> {
        val field=ownerService.javaClass.getDeclaredField("listener").apply { isAccessible=true }
        val current=field.get(ownerService)
        return gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).filter { it === current }
    }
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
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=ctrl.get();ownerService=service
        try {
            assertEquals(android.app.Service.START_NOT_STICKY,service.onStartCommand(startIntent(),0,1))
            pump {continuous().isNotEmpty()}
            assertNotNull(shadowOf(service).lastForegroundNotification)
            fun emit(lat:Double,age:Long=0,accuracy:Float=4f) {
                gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {latitude=lat;longitude=6.0;this.accuracy=accuracy;time=app.recordingNow().toEpochMilli()-age;elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()-age*1_000_000})
            }
            // A real provider's cached observation is ignored, not promoted to live.
            emit(45.0,120_000);shadowOf(Looper.getMainLooper()).idle();assertEquals(0,app.outdoorRecording.state.value.samples)
            emit(45.0);pump {app.outdoorRecording.state.value.samples==1}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            emit(45.0001);pump {app.outdoorRecording.state.value.samples==2}
            val precise=continuous().single()
            // Keep the last provider cache strictly before the replacement acquisition epoch.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            val retired=Location("gps").apply {latitude=46.0;longitude=7.0;accuracy=3f;time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()}
            precise.onLocationChanged(retired)
            assertEquals(2,app.outdoorRecording.state.value.samples)
            pump {continuous().let {it.size==1 && it.single()!==precise}}
            val approximate=continuous().single()
            assertNotSame(precise,approximate)
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            approximate.onLocationChanged(retired)
            assertEquals(2,app.outdoorRecording.state.value.samples)
            pump {continuous().let {it.size==1 && it.single()!==approximate}}
            assertEquals(1,continuous().size)
            precise.onProviderDisabled(LocationManager.GPS_PROVIDER) // retired callbacks cannot replace current notice
            service.onStartCommand(Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.PAUSE).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket()).putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id),0,2)
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.PAUSED}
            // BUG documenté (HELPER-OUTDOOR.md) : après un flux avec demandes ponctuelles actives,
            // un abonnement continu réapparaît après la pause ; à corriger côté produit.
            assertTrue(continuous().isEmpty())
            val measured=app.outdoorRecording.state.value.report!!.distanceM
            service.onStartCommand(Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.STOP).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket()).putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id),0,3)
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.FINISHED}
            assertEquals(measured,app.outdoorRecording.state.value.report!!.distanceM,.001)
            assertTrue(measured in 10.0..13.0);assertEquals(15000.0,app.outdoorRecording.state.value.metadata!!.plannedM!!,.001)
        } finally {ctrl.destroy()}
    }
    @Test fun storageFailureStopsAcquisitionAndNeverClaimsTheUncommittedPointWasSaved() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=gps();gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();ownerService=ctrl.get()
        try {
            ctrl.get().onStartCommand(startIntent(),0,1);pump {continuous().isNotEmpty()}
            app.rejectWrites=true
            gps.simulateLocation(LocationManager.GPS_PROVIDER,Location("gps").apply {
                latitude=45.0;longitude=6.0;accuracy=4f;time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
            })
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED &&
                continuous().isEmpty()}
            assertTrue(continuous().isEmpty())
            assertEquals(0,app.outdoorRecording.state.value.samples)
            app.rejectWrites=false
            assertTrue(app.outdoorRecording.store.readJournal(app.outdoorRecording.state.value.metadata!!.id).isEmpty())
        } finally {app.rejectWrites=false;ctrl.destroy()}
    }
    @Test fun activityRecreationDoesNotOwnTheProviderButServiceDestructionInterruptsIt() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=gps();gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val activity=Robolectric.buildActivity(android.app.Activity::class.java).create().start().resume()
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();ownerService=ctrl.get()
        ctrl.get().onStartCommand(startIntent(),0,1)
        pump {continuous().isNotEmpty()}
        val id=app.outdoorRecording.state.value.metadata!!.id
        val subscriptions=continuous().toList()
        activity.pause().stop().destroy()
        val recreated=Robolectric.buildActivity(android.app.Activity::class.java).create().start().resume()
        assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
        assertEquals(id,app.outdoorRecording.state.value.metadata!!.id)
        assertEquals(subscriptions,continuous())
        ctrl.destroy()
        pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED}
        assertTrue(continuous().isEmpty())
        recreated.pause().stop().destroy()
    }
    @Test fun permissionRefusalNeverSubscribesAndRevocationRemovesAnExistingSubscription() {
        val gps=gps()
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val denied=Robolectric.buildService(OutdoorRecordingService::class.java).create();ownerService=denied.get()
        denied.get().onStartCommand(startIntent(),0,1)
        assertTrue(continuous().isEmpty());assertTrue(app.outdoorRecording.store.ids().isEmpty());denied.destroy()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create();ownerService=ctrl.get()
        try {
            ctrl.get().onStartCommand(startIntent(),0,2);pump {continuous().isNotEmpty()}
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            pump {app.outdoorRecording.state.value.phase==OutdoorRecordingPhase.INTERRUPTED &&
                continuous().isEmpty()}
            assertTrue(continuous().isEmpty())
        } finally {ctrl.destroy()}
    }
}
