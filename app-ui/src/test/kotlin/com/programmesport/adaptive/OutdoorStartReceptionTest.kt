package com.programmesport.adaptive

import android.Manifest
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exact real recording/Service admission chain; no native GPS, hardware, device or local test verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorStartReceptionTest {
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val runtime get()=app.outdoorRecording

    @Test fun deniedDispatchThenAnotherRecorderCannotAcknowledgeTheOldConfirmationEvenIfTheFailureStateWasNeverObserved()=runBlocking {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        val reception=OutdoorStartReception(runtime)
        val request=reception.prepare(runtime.state.value)!!
        val dispatched=OutdoorRecordingService.command(app,OutdoorRecordingService.START,OutdoorKind.RUN,"A",null,null,null,request.id)
        assertFalse(dispatched);assertNull(shadowOf(app).nextStartedService)
        reception.retire()
        runtime.start(OutdoorKind.RUN,"B",null,null,true,true)
        val b=runtime.state.value
        assertNull(b.message) // A failure and B success can be conflated before any UI collector resumes.
        assertFalse(reception.accept(runtime.startReceipt.value,b))
        assertNull(runtime.startReceipt.value)
        assertEquals("B",b.metadata!!.title)
        assertEquals(0,b.samples)
    }

    @Test fun onlyTheAcceptedRuntimeStartProducesOneReceiptForTheExactRequestWithNoGpsOrProgrammeCredit()=runBlocking {
        val reception=OutdoorStartReception(runtime)
        val request=reception.prepare(runtime.state.value)!!
        assertNull(runtime.startReceipt.value)
        val work=OutdoorRecordingWorkScope(request.ticket,request.expected.metadata?.id)
        assertTrue(runtime.attachService("synthetic-owner",request.ticket,work.recordingId,request.id))
        assertTrue(runtime.startFromService("synthetic-owner",work,OutdoorKind.RUN,"Exact A",null,null,true,true,request.id))
        val receipt=runtime.startReceipt.value!!;val actual=runtime.state.value
        assertEquals(request.id,receipt.requestId)
        assertEquals(request.ticket,receipt.ticket)
        assertEquals(actual.metadata!!.id,receipt.recordingId)
        assertTrue(reception.accept(receipt,actual))
        assertFalse(reception.accept(receipt,actual))
        assertEquals(0,actual.samples)
        val pace=OutdoorProgramPaceController()
        pace.start(Plan("p","Cible","run",listOf(Step("run","run",Block.MAIN,1,seconds=10,rest=0,
            paceLow=300,paceHigh=310,instruction="Cible",purpose="Course"))),receipt.recordingId)
        assertEquals(0L,pace.state.value.elapsedMs);assertEquals(0.0,pace.state.value.measuredM,0.0)
        assertFalse(pace.state.value.finished)
    }

    @Test fun retiredAndSupersededRequestsCannotAttachAServiceOrCreateAnotherOuting()=runBlocking {
        val first=OutdoorStartReception(runtime);val a=first.prepare(runtime.state.value)!!
        first.retire() // timeout/cancel/dispose all use this same production operation
        assertFalse(runtime.startRequestCurrent(a.id,a.ticket))
        assertFalse(runtime.attachService("old-owner",a.ticket,null,a.id))
        val second=OutdoorStartReception(runtime);val b=second.prepare(runtime.state.value)!!
        assertFalse(runtime.attachService("old-owner",a.ticket,null,a.id))
        val work=OutdoorRecordingWorkScope(b.ticket,null)
        assertTrue(runtime.attachService("new-owner",b.ticket,null,b.id))
        assertTrue(runtime.startFromService("new-owner",work,OutdoorKind.RUN,"B",null,null,true,true,b.id))
        val recorded=runtime.state.value;val receipt=runtime.startReceipt.value!!
        assertFalse(first.accept(receipt,recorded));assertTrue(second.accept(receipt,recorded))
        assertFalse(runtime.startFromService("new-owner",work,OutdoorKind.RUN,"Duplicate",null,null,true,true,b.id))
        assertSame(recorded,runtime.state.value)
        assertEquals(listOf(recorded.metadata!!.id),runtime.store.ids())
    }

    @Test fun aDisposedUiCannotAcknowledgeAnAlreadyCommittedReceiptAndItsLateIntentCannotWakeANewerRecorder()=runBlocking {
        val reception=OutdoorStartReception(runtime);val a=reception.prepare(runtime.state.value)!!
        val work=OutdoorRecordingWorkScope(a.ticket,null)
        assertTrue(runtime.attachService("owner",a.ticket,null,a.id))
        assertTrue(runtime.startFromService("owner",work,OutdoorKind.RUN,"A",null,null,true,true,a.id))
        val receipt=runtime.startReceipt.value!!
        reception.retire()
        assertFalse(reception.accept(receipt,runtime.state.value))
        runtime.finish()
        assertTrue(runtime.releaseService("owner",a.ticket,work.recordingId,true,"Synthetic clean stop"))
        runtime.start(OutdoorKind.RUN,"B",null,null,true,true)
        val b=runtime.state.value
        val service=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            service.get().onStartCommand(android.content.Intent(app,OutdoorRecordingService::class.java)
                .setAction(OutdoorRecordingService.START).putExtra(OutdoorRecordingService.START_REQUEST,a.id)
                .putExtra(OutdoorRecordingService.COMMAND_TICKET,a.ticket).putExtra("consent",true).putExtra("kind","RUN"),0,9)
            assertSame(b,runtime.state.value)
            assertFalse(runtime.serviceAttached)
            assertFalse(reception.accept(receipt,b))
        } finally {service.destroy()}
    }
    @Test fun firstGpsWarningAndStateFlowConflationDoNotLoseTheCommittedRequest()=runBlocking {
        val reception=OutdoorStartReception(runtime)
        val request=reception.prepare(runtime.state.value)!!
        val work=OutdoorRecordingWorkScope(request.ticket,null)
        assertTrue(runtime.attachService("owner",request.ticket,null,request.id))
        assertTrue(runtime.startFromService("owner",work,OutdoorKind.RUN,"A",null,null,true,true,request.id))
        val receipt=runtime.startReceipt.value!!
        val firstView=runtime.state.value
        val acquisition=runtime.beginAcquisition("owner",request.ticket,receipt.recordingId,1_000,true)!!
        runtime.sourceStatus(acquisition,OutdoorLocationStatus.STALE,"Signal GPS en attente")
        assertNotSame(firstView,runtime.state.value)
        assertTrue(reception.accept(receipt,firstView)) // collector may still hold the pre-warning view
        assertFalse(reception.accept(receipt,runtime.state.value))
        assertEquals("Signal GPS en attente",runtime.state.value.message)
        assertEquals(0,runtime.state.value.samples)
    }

    @Test fun sameSourceInterruptionBeforeTheUiCollectsStillAcknowledgesTheCommittedStartOnlyOnce()=runBlocking {
        val reception=OutdoorStartReception(runtime)
        val request=reception.prepare(runtime.state.value)!!
        val work=OutdoorRecordingWorkScope(request.ticket,null)
        runtime.attachService("owner",request.ticket,null,request.id)
        assertTrue(runtime.startFromService("owner",work,OutdoorKind.RUN,"A",null,null,true,true,request.id))
        val receipt=runtime.startReceipt.value!!
        assertTrue(runtime.interruptFromService("owner",work,"GPS indisponible"))
        assertEquals(OutdoorRecordingPhase.INTERRUPTED,runtime.state.value.phase)
        assertTrue(reception.accept(receipt,runtime.state.value))
        assertFalse(reception.accept(receipt,runtime.state.value))
        assertEquals(receipt.recordingId,runtime.state.value.metadata!!.id)
    }

}
