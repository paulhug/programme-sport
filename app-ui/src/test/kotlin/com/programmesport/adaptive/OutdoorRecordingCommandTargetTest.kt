package com.programmesport.adaptive

import com.programmesport.outing.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OutdoorRecordingCommandTargetTest {
    private class Journal:OutingPersistence {
        val frames=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {frames.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=frames[id]?.toList().orEmpty()
        override fun ids()=frames.keys.toList()
        override fun delete(id:String)=frames.remove(id)!=null
    }
    @Test fun serviceActorAdmissionCannotControlNewOutingAfterWaitingForTheRuntimeMutex()=runBlocking {
        var now=Instant.parse("2026-11-13T10:00:00Z")
        val journal=Journal()
        val runtime=OutdoorRecordingRuntime(OutingStore(journal)){now}
        runtime.start(OutdoorKind.RUN,"A",null,null,true,true)
        val first=runtime.commandTarget(runtime.state.value.metadata!!.id)!!
        runtime.accept(45.0,6.0,now,5.0,null)
        now=now.plusSeconds(10);runtime.accept(45.0001,6.0,now,5.0,null)
        runtime.finishWithTicket(first.ticket,first.recordingId)
        now=now.plusSeconds(1);runtime.start(OutdoorKind.RUN,"B",null,null,true,true)
        val second=runtime.commandTarget(runtime.state.value.metadata!!.id)!!
        assertEquals("An outing change does not itself rotate the reset ticket",first.ticket,second.ticket)
        assertNotEquals(first.recordingId,second.recordingId)
        val before=journal.lines(second.recordingId)
        assertFalse(runtime.matchesCommandTarget(first))
        assertNull(runtime.commandTarget(first.recordingId))
        assertFalse(runtime.attachService("retired-producer",first.ticket,first.recordingId))
        assertFalse(runtime.serviceAttached)
        assertTrue(runtime.attachService("current-producer",second.ticket,second.recordingId))
        assertTrue(runtime.releaseService("current-producer",second.ticket,true,"synthetic clean detach"))
        assertTrue(runCatching {runtime.pauseWithTicket(first.ticket,first.recordingId)}.isFailure)
        assertTrue(runCatching {runtime.resumeWithTicket(first.ticket,true,true,first.recordingId)}.isFailure)
        assertTrue(runCatching {runtime.finishWithTicket(first.ticket,first.recordingId)}.isFailure)
        assertEquals(before,journal.lines(second.recordingId))
        assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        assertTrue(runtime.matchesCommandTarget(second))
        runtime.pauseWithTicket(second.ticket,second.recordingId)
        assertEquals(OutdoorRecordingPhase.PAUSED,runtime.state.value.phase)
        runtime.resumeWithTicket(second.ticket,true,true,second.recordingId)
        runtime.finishWithTicket(second.ticket,second.recordingId)
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
        assertEquals(2,runtime.store.loadRecording(first.recordingId)!!.samples.size)
        assertEquals(setOf(first.recordingId,second.recordingId),journal.ids().toSet())
    }

    @Test fun interruptedOutingCanBeExplicitlyFinishedWithItsOriginalProofWithoutFabricatingMoreSamples()=runBlocking {
        var now=Instant.parse("2026-11-13T11:00:00Z")
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}
        runtime.start(OutdoorKind.WALK,"Interrompue",null,null,true,true)
        val target=runtime.commandTarget(runtime.state.value.metadata!!.id)!!
        runtime.accept(45.0,6.0,now,5.0,null)
        runtime.interrupt("Localisation retirée")
        now=now.plusSeconds(60)
        runtime.finishWithTicket(target.ticket,target.recordingId)
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
        assertTrue(runtime.state.value.incomplete)
        assertEquals(1,runtime.store.loadRecording(target.recordingId)!!.samples.size)
        assertFalse(runtime.matchesCommandTarget(target.copy(ticket="retired-reset-ticket")))
    }
}
