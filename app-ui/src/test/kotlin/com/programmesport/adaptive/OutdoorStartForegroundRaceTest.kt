package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

class OutdoorStartRaceApplication:TestSportApplication() {
    @Volatile var beforeIds:(()->Unit)?=null
    override fun createOutingStore()=OutingStore(object:OutingPersistence {
        private val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids():List<String> {beforeIds?.invoke();return rows.keys.toList()}
        override fun delete(id:String)=rows.remove(id)!=null
    })
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=OutdoorStartRaceApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorStartForegroundRaceTest {
    @Test fun anObsoleteIntentCannotStopBWhileItsForegroundExistsButItsRuntimeAttachIsWaitingForIo()=runBlocking {
        val app=ApplicationProvider.getApplicationContext<OutdoorStartRaceApplication>()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS)
        val runtime=app.outdoorRecording
        val first=OutdoorStartReception(runtime);val a=first.prepare(runtime.state.value)!!
        first.retire()
        val second=OutdoorStartReception(runtime);val b=second.prepare(runtime.state.value)!!
        fun intent(request:OutdoorRecordingStartRequest,title:String)=Intent(app,OutdoorRecordingService::class.java)
            .setAction(OutdoorRecordingService.START).putExtra(OutdoorRecordingService.START_REQUEST,request.id)
            .putExtra(OutdoorRecordingService.COMMAND_TICKET,request.ticket)
            .putExtra("consent",true).putExtra("kind","RUN").putExtra("title",title)
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        app.beforeIds={app.beforeIds=null;entered.countDown();check(release.await(5,TimeUnit.SECONDS))}
        val read=async(Dispatchers.Default) {runtime.refresh()}
        val control=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val service=control.get()
            service.onStartCommand(intent(b,"Synthetic B"),0,1)
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(runtime.serviceAttached) // the real runtime mutex is held by journal IO
            val notice=requireNotNull(shadowOf(service).lastForegroundNotification)
            service.onStartCommand(intent(a,"Obsolete A"),0,2)
            assertFalse("Stale A must not stop B's pending foreground owner",shadowOf(service).isStoppedBySelf)
            assertSame(notice,shadowOf(service).lastForegroundNotification)
            release.countDown();read.await()
            val deadline=System.nanoTime()+10_000_000_000L
            while(runtime.startReceipt.value==null && System.nanoTime()<deadline) {
                shadowOf(Looper.getMainLooper()).idle();Thread.yield()
            }
            val receipt=requireNotNull(runtime.startReceipt.value)
            assertEquals(b.id,receipt.requestId)
            assertEquals("Synthetic B",runtime.state.value.metadata!!.title)
            assertFalse(first.accept(receipt,runtime.state.value))
            assertTrue(second.accept(receipt,runtime.state.value))
            assertEquals(listOf(receipt.recordingId),runtime.store.ids())
        } finally {
            release.countDown();read.await();control.destroy();shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
