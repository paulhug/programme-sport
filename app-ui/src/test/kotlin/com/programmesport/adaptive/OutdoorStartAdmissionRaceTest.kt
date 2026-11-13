package com.programmesport.adaptive

import com.programmesport.outing.*
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Real OutingStore IO boundaries; retirement is tested on either side of admission. */
class OutdoorStartAdmissionRaceTest {
    private class Journal:OutingPersistence {
        val rows=linkedMapOf<String,MutableList<String>>()
        @Volatile var beforeIds:(()->Unit)?=null
        @Volatile var beforeAppend:(()->Unit)?=null
        override fun append(id:String,line:String) {beforeAppend?.invoke();rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids():List<String> {beforeIds?.invoke();return rows.keys.toList()}
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private val at=Instant.parse("2026-11-13T10:00:00Z")

    @Test fun retirementAndReplacementDuringRefreshRejectAWithoutWritingAndOnlyBReceivesItsOwnStart()=runBlocking {
        val journal=Journal();val runtime=OutdoorRecordingRuntime(OutingStore(journal)){at}
        val receptionA=OutdoorStartReception(runtime);val a=receptionA.prepare(runtime.state.value)!!
        val workA=OutdoorRecordingWorkScope(a.ticket,null)
        assertTrue(runtime.attachService("owner",a.ticket,null,a.id))
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        journal.beforeIds={journal.beforeIds=null;entered.countDown();check(release.await(5,TimeUnit.SECONDS))}
        val operationA=async(Dispatchers.Default) {runtime.startFromService("owner",workA,OutdoorKind.RUN,"A",null,null,true,true,a.id)}
        val receptionB=OutdoorStartReception(runtime)
        val b=try {
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            receptionA.retire()
            receptionB.prepare(runtime.state.value)!!
        } finally {release.countDown()}
        assertFalse(operationA.await())
        assertTrue(journal.rows.isEmpty());assertNull(runtime.startReceipt.value)
        val workB=OutdoorRecordingWorkScope(b.ticket,null)
        assertTrue(runtime.startFromService("owner",workB,OutdoorKind.RUN,"B",null,null,true,true,b.id))
        val receipt=runtime.startReceipt.value!!
        assertEquals("B",runtime.state.value.metadata!!.title)
        assertFalse(receptionA.accept(receipt,runtime.state.value));assertTrue(receptionB.accept(receipt,runtime.state.value))
        assertEquals(listOf(receipt.recordingId),runtime.store.ids())
    }

    @Test fun retirementAfterStoreCreateAdmissionCannotRollBackAOrLetBStealItsReceipt()=runBlocking {
        val journal=Journal();val runtime=OutdoorRecordingRuntime(OutingStore(journal)){at}
        val receptionA=OutdoorStartReception(runtime);val a=receptionA.prepare(runtime.state.value)!!
        val workA=OutdoorRecordingWorkScope(a.ticket,null)
        assertTrue(runtime.attachService("owner",a.ticket,null,a.id))
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        journal.beforeAppend={journal.beforeAppend=null;entered.countDown();check(release.await(5,TimeUnit.SECONDS))}
        val operationA=async(Dispatchers.Default) {runtime.startFromService("owner",workA,OutdoorKind.RUN,"A",null,null,true,true,a.id)}
        val receptionB=OutdoorStartReception(runtime)
        try {
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            assertEquals(OutdoorRecordingPhase.EMPTY,runtime.state.value.phase)
            receptionA.retire()
            assertNull("A is admitted even though its first metadata append has not returned",receptionB.prepare(runtime.state.value))
            assertFalse(runtime.startRequestCurrent(a.id,a.ticket))
        } finally {release.countDown()}
        assertTrue(operationA.await())
        val receipt=runtime.startReceipt.value!!
        assertEquals(a.id,receipt.requestId)
        assertEquals("A",runtime.store.metadata(receipt.recordingId)!!.title)
        assertFalse(receptionA.accept(receipt,runtime.state.value));assertFalse(receptionB.accept(receipt,runtime.state.value))
        assertEquals(listOf(receipt.recordingId),runtime.store.ids())
        assertEquals(0,runtime.state.value.samples)
        assertTrue(runtime.store.loadRecording(receipt.recordingId)!!.samples.isEmpty())
    }
}
