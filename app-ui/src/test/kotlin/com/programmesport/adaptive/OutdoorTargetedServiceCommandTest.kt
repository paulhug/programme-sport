package com.programmesport.adaptive

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Real packet producer and service actor; acquisition is not started by this synthetic runtime fixture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorTargetedServiceCommandTest {
    @Test fun expiredDialogTargetCannotBeReboundToNewOutingByPacketProducerOrDelayedServiceDelivery()=runBlocking {
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val runtime=app.outdoorRecording
        runtime.start(OutdoorKind.WALK,"SYNTHETIC A",null,null,true,true)
        val first=runtime.commandTarget(runtime.state.value.metadata!!.id)!!
        OutdoorRecordingService.command(app,OutdoorRecordingService.PAUSE,OutdoorKind.WALK,"A",null,null,first)
        val delayed=requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(first.recordingId,delayed.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
        runtime.finishWithTicket(first.ticket,first.recordingId)
        runtime.start(OutdoorKind.WALK,"SYNTHETIC B",null,null,true,true)
        val current=runtime.commandTarget(runtime.state.value.metadata!!.id)!!
        assertEquals(first.ticket,current.ticket)
        OutdoorRecordingService.command(app,OutdoorRecordingService.STOP,OutdoorKind.WALK,"A",null,null,first)
        assertNull("A stale target must never be replaced by B's current identity",shadowOf(app).nextStartedService)
        OutdoorRecordingService.command(app,OutdoorRecordingService.PAUSE,OutdoorKind.WALK,"B",null,null,current)
        val fresh=requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(current.recordingId,fresh.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
        assertEquals(current.ticket,fresh.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            controller.get().onStartCommand(delayed,0,1)
            val barrier=CompletableDeferred<Unit>()
            val work: suspend (OutdoorRecordingWorkScope) -> Unit = { barrier.complete(Unit); Unit }
            controller.get().javaClass.getDeclaredMethod("enqueue", OutdoorRecordingWorkScope::class.java,
                kotlin.jvm.functions.Function2::class.java).apply { isAccessible = true }
                .invoke(controller.get(), OutdoorRecordingWorkScope(null, null), work)
            val deadline=System.nanoTime()+10_000_000_000L
            while(!barrier.isCompleted && System.nanoTime()<deadline){shadowOf(Looper.getMainLooper()).idle();Thread.yield()}
            assertTrue(barrier.isCompleted)
            assertEquals(current.recordingId,runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            assertFalse(runtime.serviceAttached)
            assertEquals(2,runtime.store.ids().size)
        } finally {controller.destroy();runtime.finishWithTicket(current.ticket,current.recordingId)}
    }
}
