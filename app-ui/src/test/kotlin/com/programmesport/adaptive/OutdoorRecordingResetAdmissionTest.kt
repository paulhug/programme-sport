package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingPersistence
import com.programmesport.outing.OutingStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Only the recording port is an explicit memory fixture; real Service/Intent/GPS-controller admission is exercised. */
class OutdoorResetAdmissionApplication:TestSportApplication() {
    var guidanceCreations=0
    override fun createOutdoorGuidanceRuntime():OutdoorGuidanceRuntime {
        guidanceCreations++
        return super.createOutdoorGuidanceRuntime()
    }
    override fun createOutingStore()=OutingStore(object:OutingPersistence {
        private val data=linkedMapOf<String,List<String>>()
        override fun append(id:String,line:String) {data[id]=data[id].orEmpty()+line}
        override fun lines(id:String)=data[id].orEmpty()
        override fun ids()=data.keys.toList()
        override fun delete(id:String)=data.remove(id)!=null
    })
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=OutdoorResetAdmissionApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorRecordingResetAdmissionTest {
    private val app get()=ApplicationProvider.getApplicationContext<OutdoorResetAdmissionApplication>()
    private fun enableGps() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
    }
    private fun await(label:String,condition:()->Boolean) {
        val deadline=System.nanoTime()+10_000_000_000L
        while(!condition() && System.nanoTime()<deadline) {shadowOf(Looper.getMainLooper()).idle();Thread.yield()}
        assertTrue(label,condition())
    }

    @Test fun anIntentSentBeforeResetCannotAttachWhileANewExplicitIntentStillStartsAndStopsNormally() {
        enableGps()
        val runtime=app.outdoorRecording
        OutdoorRecordingService.command(app,OutdoorRecordingService.START,OutdoorKind.WALK,"SYNTHETIC stale command")
        val old=requireNotNull(shadowOf(app).nextStartedService)
        assertNotNull(old.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        runBlocking {OutdoorLocalDataReset.purge(app) {}}
        val staleController=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val stale=staleController.get()
        var staleDestroyed=false
        assertFalse("onCreate must not attach an unadmitted producer",runtime.serviceAttached)
        try {
            stale.onStartCommand(old,0,1)
            await("The stale command must stop itself") {shadowOf(stale).isStoppedBySelf}
            assertFalse(runtime.serviceAttached);assertTrue(runtime.store.ids().isEmpty())
            assertEquals(OutdoorRecordingPhase.EMPTY,runtime.state.value.phase)
            assertTrue(shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            OutdoorRecordingService.command(app,OutdoorRecordingService.START,OutdoorKind.WALK,"SYNTHETIC new command")
            val fresh=requireNotNull(shadowOf(app).nextStartedService)
            assertNotEquals(old.getStringExtra(OutdoorRecordingService.COMMAND_TICKET),fresh.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
            val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create()
            try {
                val service=controller.get();service.onStartCommand(fresh,0,2)
                await("The new explicit command must own the recorder") {runtime.serviceAttached&&runtime.state.value.phase==OutdoorRecordingPhase.RECORDING}
                val identity=requireNotNull(runtime.state.value.metadata).id
                staleController.destroy()
                staleDestroyed=true
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(runtime.serviceAttached);assertEquals(identity,runtime.state.value.metadata!!.id)
                assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
                OutdoorRecordingService.command(app,OutdoorRecordingService.STOP)
                service.onStartCommand(requireNotNull(shadowOf(app).nextStartedService),0,3)
                await("An explicit STOP still finishes normally") {runtime.state.value.phase==OutdoorRecordingPhase.FINISHED}
            } finally {controller.destroy()}
            await("The admitted owner must detach after destruction") {!runtime.serviceAttached}
        } finally {
            if(!staleDestroyed) staleController.destroy()
        }
    }

    @Test fun anUnstampedIntentCannotAttachOrReadGpsEvenWithConsentAndLocationPermission() {
        enableGps()
        val runtime=app.outdoorRecordingForReset
        assertEquals(0,app.guidanceCreations)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            val service=controller.get()
            val missing=Intent(app,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.START)
                .putExtra("consent",true).putExtra("kind","WALK").putExtra("title","SYNTHETIC missing ticket")
            service.onStartCommand(missing,0,1)
            await("An unstamped command must stop itself") {shadowOf(service).isStoppedBySelf}
            assertFalse(runtime.serviceAttached);assertTrue(runtime.store.ids().isEmpty())
            assertEquals(0,app.guidanceCreations)
            assertTrue(shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        } finally {controller.destroy()}
    }

    @Test fun aColdUnfinishedRecordingRefusesBeforeLazyGuidanceCanEraseItsExpiredSnapshot()=runBlocking {
        val runtime=app.outdoorRecordingForReset
        val meta=com.programmesport.outing.OutingMetadata("SYNTHETIC-cold-recording",OutdoorKind.WALK,
            "SYNTHETIC unfinished disk recording",1000)
        runtime.store.create(meta)
        com.programmesport.outing.OutdoorUse.Session(meta.id,meta.kind,null,runtime.store).start(java.time.Instant.ofEpochMilli(1000))
        assertEquals(OutdoorRecordingPhase.EMPTY,runtime.state.value.phase)
        assertEquals(0,app.guidanceCreations)
        val snapshot=java.io.File(app.noBackupFilesDir,"outdoor-guidance/resume.json")
        check(snapshot.parentFile.mkdirs() || snapshot.parentFile.isDirectory)
        snapshot.writeText("""{"v":1,"savedAt":0,"routeKey":"SYNTHETIC-expired","state":"ON_ROUTE","movingMs":0,"movingM":0,"reached":[]}""")
        val before=snapshot.readBytes()
        assertTrue(OutdoorLocalDataReset.hasStoredData(app))
        var joined=false
        val refusal=runCatching {OutdoorLocalDataReset.purge(app) {joined=true}}.exceptionOrNull() as OutdoorLocalResetRefused
        assertEquals(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED,refusal.problem)
        assertFalse(joined);assertEquals(0,app.guidanceCreations)
        assertArrayEquals(before,snapshot.readBytes())
        assertEquals(listOf(meta.id),runtime.store.ids())
        assertEquals(com.programmesport.outing.RecorderPhase.RECORDING,runtime.store.loadRecording(meta.id)!!.phase)
    }
}
