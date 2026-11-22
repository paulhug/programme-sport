package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.*
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.*
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

class ServiceConvergenceApplication:TestSportApplication() {
    val journal=GateJournal()
    fun recordingNow():Instant=Instant.ofEpochMilli(1_800_000_000_000L+SystemClock.elapsedRealtime())
    override fun createOutingStore()=OutingStore(journal)
    override fun createOutdoorRecordingRuntime()=OutdoorRecordingRuntime(createOutingStore(),::recordingNow)
    class GateJournal:OutingPersistence {
        private val rows=ConcurrentHashMap<String,CopyOnWriteArrayList<String>>()
        val failSample=AtomicBoolean(false)
        val blockSample=AtomicBoolean(false)
        val readsUnavailable=AtomicBoolean(false)
        @Volatile var entered=CountDownLatch(1)
        @Volatile var release=CountDownLatch(1)
        @Volatile var blockRead:CountDownLatch?=null
        @Volatile var releaseRead:CountDownLatch?=null
        override fun append(id:String,line:String) {
            if("\"sample\"" in line) {
                if(blockSample.getAndSet(false)) {entered.countDown();check(release.await(10,TimeUnit.SECONDS))}
                if(failSample.getAndSet(false))throw IOException("SYNTHETIC sample append unavailable")
            }
            rows.getOrPut(id){CopyOnWriteArrayList()}+=line
        }
        override fun lines(id:String):List<String> {
            if(readsUnavailable.get())throw IOException("SYNTHETIC journal read unavailable")
            blockRead?.let {waiting ->blockRead=null;waiting.countDown();check(releaseRead!!.await(10,TimeUnit.SECONDS))}
            return rows[id]?.toList().orEmpty()
        }
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
        fun raw(id:String)=rows[id]?.toList().orEmpty()
    }
}

/** Real actor/service/runtime and Android provider API, controlled journal and synthetic positions only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=ServiceConvergenceApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorServiceConvergenceTest {
    private val app get()=ApplicationProvider.getApplicationContext<ServiceConvergenceApplication>()
    private val runtime get()=app.outdoorRecording
    private fun pump(label:String,done:()->Boolean) {
        val end=System.nanoTime()+10_000_000_000L
        while(!done() && System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();Thread.yield()}
        assertTrue("$label: phase=${runtime.state.value.phase}, attached=${runtime.serviceAttached}, message=${runtime.state.value.message}",done())
    }
    private fun gps()=shadowOf(app.getSystemService(LocationManager::class.java))
    private fun permission() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        gps().setLocationEnabled(true);gps().setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        gps().setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
    }
    private fun command(action:String)=Intent(app,OutdoorRecordingService::class.java).setAction(action)
        .putExtra(OutdoorRecordingService.COMMAND_TICKET,runtime.commandTicket())
        .putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,runtime.state.value.metadata?.id)
        .putExtra("consent",true).putExtra("kind","RUN").putExtra("title","Synthetic convergence")
    private fun fix(lat:Double)=Location(LocationManager.GPS_PROVIDER).apply {
        latitude=lat;longitude=6.0;accuracy=4f
        time=app.recordingNow().toEpochMilli();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
    }
    private lateinit var ownerService: OutdoorRecordingService
    // getCurrentLocation adds a temporary Android listener beside the service's continuous callback.
    private fun continuousListeners() = gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).filter {
        it === ownerService.javaClass.getDeclaredField("listener").apply { isAccessible=true }.get(ownerService)
    }
    private fun listener()=continuousListeners().single()
    private fun owner(service:OutdoorRecordingService)=service.javaClass.getDeclaredField("serviceOwner").apply{isAccessible=true}.get(service) as String
    private fun acquisition(service:OutdoorRecordingService)=service.javaClass.getDeclaredField("activeAcquisition").apply{isAccessible=true}.get(service) as OutdoorRecordingAcquisition
    /** Inject at the real actor boundary; no fake catch/failClosed implementation and no production test hook. */
    private fun enqueue(service:OutdoorRecordingService,context:OutdoorRecordingWorkScope,action:suspend (OutdoorRecordingWorkScope)->Unit) {
        service.javaClass.getDeclaredMethod("enqueue",OutdoorRecordingWorkScope::class.java,kotlin.jvm.functions.Function2::class.java)
            .apply{isAccessible=true}.invoke(service,context,action)
    }

    @Test fun appendFailureCannotLeakItsUncommittedPointThroughAProviderRestartOrAReopenedAndNewOuting()=runBlocking {
        permission()
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get();ownerService=service
        try {
            service.onStartCommand(command(OutdoorRecordingService.START),0,1)
            pump("first acquisition"){continuousListeners().size==1}
            val old=listener();val oldId=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
            val oldToken=acquisition(service);val serviceOwner=owner(service)
            old.onLocationChanged(fix(45.0));pump("first committed sample"){runtime.state.value.samples==1}
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            old.onLocationChanged(fix(45.0001));pump("second committed sample"){runtime.state.value.samples==2}
            val before=runtime.state.value
            app.journal.failSample.set(true);app.journal.blockSample.set(true)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            old.onLocationChanged(fix(45.0002))
            pump("append entered while canonical runtime mutex is held"){app.journal.entered.count==0L}
            old.onProviderDisabled(LocationManager.GPS_PROVIDER) // retires the receipt before the append actually fails
            app.journal.release.countDown()
            val failureHandled=AtomicBoolean(false)
            enqueue(service,OutdoorRecordingWorkScope(ticket,oldId)){failureHandled.set(true)}
            pump("tainted RAM is interrupted and its real provider removed") {
                failureHandled.get() && runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED && gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()
            }
            assertEquals(oldId,runtime.state.value.metadata!!.id)
            assertTrue(runtime.state.value.message!!.contains("non confirmée"))
            assertEquals(before.samples,runtime.state.value.samples)
            assertEquals(before.report!!.distanceM,runtime.state.value.report!!.distanceM,0.0)
            assertEquals(2,runtime.store.loadRecording(oldId)!!.samples.size)
            val confirmedFrames=app.journal.raw(oldId)
            app.journal.readsUnavailable.set(true)
            assertTrue(runCatching {runtime.inspect(oldId)}.isFailure)
            assertEquals(confirmedFrames,app.journal.raw(oldId))
            assertEquals(oldId,runtime.state.value.metadata!!.id);assertEquals(2,runtime.state.value.samples)
            assertEquals(OutdoorRecordingPhase.INTERRUPTED,runtime.state.value.phase)
            app.journal.readsUnavailable.set(false)
            runtime.finishWithTicket(ticket,oldId)
            service.onStartCommand(command(OutdoorRecordingService.START),0,2)
            pump("the same actor handles the next explicit start after failure") {
                runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && runtime.state.value.metadata?.id!=oldId &&
                    continuousListeners().size==1
            }
            val current=listener();val newId=runtime.state.value.metadata!!.id;val newToken=acquisition(service)
            current.onLocationChanged(fix(45.1));pump("only the new producer commits"){runtime.state.value.samples==1}
            val barrier=AtomicBoolean(false)
            enqueue(service,OutdoorRecordingWorkScope(ticket,oldId,oldToken)){throw IOException("SYNTHETIC old actor work")}
            enqueue(service,OutdoorRecordingWorkScope(ticket,newId,newToken)){barrier.set(true)}
            pump("the actor survives a failed work from the old identity"){barrier.get()}
            assertSame(current,listener());assertEquals(newId,runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            old.onLocationChanged(fix(47.0));old.onProviderDisabled(LocationManager.GPS_PROVIDER)
            val entered=CountDownLatch(1);val release=CountDownLatch(1)
            app.journal.blockRead=entered;app.journal.releaseRead=release
            val holding=async(Dispatchers.Default){runtime.hasTrace(newId)}
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val oldDestroy=async(Dispatchers.Default){runtime.releaseService(serviceOwner,ticket,oldId,false,"SYNTHETIC delayed destruction")}
            release.countDown();assertTrue(holding.await());assertFalse(oldDestroy.await())
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase);assertSame(current,listener())
            assertEquals(1,runtime.state.value.samples);assertEquals(0.0,runtime.state.value.report!!.distanceM,0.0)
            assertEquals(2,runtime.store.loadRecording(oldId)!!.samples.size)
            runtime.finishWithTicket(ticket,newId)
        } finally {app.journal.readsUnavailable.set(false);app.journal.release.countDown();app.journal.releaseRead?.countDown();controller.destroy()}
    }

    @Test fun aNewResumeForegroundReceiptSurvivesTheEarlierActorsFailureAndActualDestructionStillInterruptsTheCurrentProducer() {
        permission()
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get();ownerService=service
        val release=CompletableDeferred<Unit>();var destroyed=false
        try {
            service.onStartCommand(command(OutdoorRecordingService.START),0,1)
            pump("first acquisition"){continuousListeners().size==1}
            val old=listener();val token=acquisition(service);val id=runtime.state.value.metadata!!.id
            val entered=AtomicBoolean(false)
            enqueue(service,OutdoorRecordingWorkScope(token.ticket,id,token)) {
                entered.set(true);release.await();throw IOException("SYNTHETIC current actor failure")
            }
            pump("old actor work is suspended"){entered.get()}
            service.onStartCommand(command(OutdoorRecordingService.RESUME),0,2) // real newer foreground receipt, actor still blocked
            release.complete(Unit)
            pump("new resume has a new acquisition and the actor did not die") {
                runtime.state.value.phase==OutdoorRecordingPhase.RECORDING &&
                    continuousListeners().let {it.size==1 && it.single()!==old}
            }
            assertFalse("Old cleanup must not remove the newer foreground receipt",shadowOf(service).isForegroundStopped)
            val current=listener();current.onLocationChanged(fix(45.0))
            pump("newly resumed producer commits"){runtime.state.value.samples==1}
            old.onLocationChanged(fix(46.0));assertEquals(1,runtime.state.value.samples)
            controller.destroy();destroyed=true
            pump("real destruction retires this producer rather than inheriting the old cleanStop flag") {
                !runtime.serviceAttached && runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED
            }
            assertTrue(gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            assertEquals(id,runtime.state.value.metadata!!.id)
            assertEquals(1,runtime.store.loadRecording(id)!!.samples.size)
            assertNotEquals(RecorderPhase.STOPPED,runtime.store.loadRecording(id)!!.phase)
        } finally {release.complete(Unit);if(!destroyed)controller.destroy()}
    }

    @Test fun aColdUnfinishedJournalRefusesNewStartAndOnlyExplicitCurrentTicketResumeReanchorsBeforePauseAndPermissionlessStop() {
        permission()
        val at=app.recordingNow().minusSeconds(20);val store=OutingStore(app.journal)
        val id="SYNTHETIC-cold-source"
        store.create(OutingMetadata(id,OutdoorKind.RUN,"Synthetic previous process",at.toEpochMilli()))
        OutdoorUse.Session(id,OutdoorKind.RUN,null,store).also {
            it.start(at);it.accept(45.0,6.0,at,4.0,null);it.accept(45.0001,6.0,at.plusSeconds(10),4.0,null)
        }
        val original=app.journal.raw(id)
        assertEquals(OutdoorRecordingPhase.EMPTY,runtime.state.value.phase)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get();ownerService=service
        try {
            service.onStartCommand(command(OutdoorRecordingService.START),0,1)
            pump("cold unfinished journal is surfaced without another recording") {runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED}
            assertEquals(setOf(id),runtime.store.ids().toSet());assertEquals(original,app.journal.raw(id))
            assertTrue(gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
            service.onStartCommand(command(OutdoorRecordingService.RESUME).putExtra(OutdoorRecordingService.COMMAND_TICKET,"SYNTHETIC-old-process-ticket"),0,2)
            assertEquals(original,app.journal.raw(id));assertEquals(OutdoorRecordingPhase.INTERRUPTED,runtime.state.value.phase)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            service.onStartCommand(command(OutdoorRecordingService.RESUME),0,3)
            pump("explicit current receipt restores the same canonical recording"){runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && continuousListeners().size==1}
            val before=runtime.state.value.report!!.distanceM;val resumed=listener()
            val cached=fix(46.0).apply {elapsedRealtimeNanos-=1_000_000_000L;time-=1_000}
            resumed.onLocationChanged(cached)
            resumed.onLocationChanged(fix(45.005));pump("first post-resume fix anchors without bridging"){runtime.state.value.samples==3}
            assertEquals(before,runtime.state.value.report!!.distanceM,0.0)
            service.onStartCommand(command(OutdoorRecordingService.PAUSE),0,4)
            pump("pause removes acquisition without a map") {runtime.state.value.phase==OutdoorRecordingPhase.PAUSED && gps().getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty()}
            resumed.onLocationChanged(fix(47.0));assertEquals(3,runtime.state.value.samples)
            shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
            service.onStartCommand(command(OutdoorRecordingService.STOP),0,5)
            pump("canonical finish works after permission withdrawal") {runtime.state.value.phase==OutdoorRecordingPhase.FINISHED}
            assertEquals(id,runtime.state.value.metadata!!.id);assertEquals(3,runtime.store.loadRecording(id)!!.samples.size)
            assertEquals(RecorderPhase.STOPPED,runtime.store.loadRecording(id)!!.phase)
            assertTrue(runtime.state.value.incomplete)
        } finally {controller.destroy()}
    }
}
