package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Canonical runtime/journal with controlled IO blocking; source data are synthetic, never hardware proof. */
class OutdoorRecordingSourceRaceTest {
    private class Journal:OutingPersistence {
        val rows=linkedMapOf<String,MutableList<String>>()
        @Volatile var entered:CountDownLatch?=null
        @Volatile var release:CountDownLatch?=null
        override fun append(id:String,line:String){rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String):List<String> {
            val waiting=entered
            if(waiting!=null){entered=null;waiting.countDown();check(release!!.await(5,TimeUnit.SECONDS))}
            return rows[id]?.toList().orEmpty()
        }
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private val at=Instant.parse("2026-11-13T10:00:00Z")
    private fun fix(nanos:Long,lat:Double)=OutdoorLocationFix(GeoPoint(lat,6.0),4.0,nanos,"synthetic")

    @Test fun providerRevisionKeepsRecordingIdentityButOldProducerCannotAddFixOrInterruptItsReplacement()=runBlocking {
        var now=at;val store=OutingStore(Journal());val runtime=OutdoorRecordingRuntime(store){now}
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
        assertTrue(runtime.attachService("service",ticket,id))
        val first=runtime.beginAcquisition("service",ticket,id,1_000,true)!!
        assertTrue(runtime.acceptFromService(first,fix(1_000,45.0),now,null,{1_000}){true})
        now=at.plusSeconds(10)
        assertTrue(runtime.acceptFromService(first,fix(10_000_001_000,45.0001),now,null,{10_000_001_000}){true})
        val before=runtime.state.value.report!!
        assertTrue(runtime.retireAcquisition(first))
        now=at.plusSeconds(12)
        val second=runtime.beginAcquisition("service",ticket,id,12_000_001_000,false)!!
        val stale=OutdoorRecordingWorkScope(ticket,id,first)
        assertFalse(runtime.failClosedFromService("service",stale,"Old failure"))
        assertFalse(runtime.interruptFromService("service",stale,"Old interrupt"))
        assertFalse(runtime.sourceStatus(first,OutdoorLocationStatus.STALE,"Old status"))
        assertFalse(runtime.acceptFromService(first,fix(13_000_001_000,46.0),now,null,{13_000_001_000}){true})
        assertFalse(runtime.acceptFromService(second,fix(11_000_001_000,46.0),now,null,{13_000_001_000}){true})
        now=at.plusSeconds(15)
        assertTrue(runtime.acceptFromService(second,fix(15_000_001_000,45.0005),now,null,{15_000_001_000}){true})
        assertEquals(before.distanceM,runtime.state.value.report!!.distanceM,0.0)
        assertEquals(OutdoorLocationPermission.APPROXIMATE,runtime.position.value.permission)
        now=at.plusSeconds(20)
        runtime.acceptFromService(second,fix(20_000_001_000,45.0006),now,null,{20_000_001_000}){true}
        assertEquals(id,runtime.state.value.metadata!!.id);assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        assertTrue(runtime.state.value.incomplete)
        runtime.finish()
        val raw=store.loadRecording(id)!!
        assertEquals(4,raw.samples.size);assertEquals(listOf(2,2),MeasuredTrace.legs(raw.samples,store.readMarks(id)).map{it.size})
        assertEquals(raw.distanceM,runtime.state.value.report!!.distanceM,0.0)
    }

    @Test fun permissionIsRecheckedAfterTheActualRuntimeMutexWaitBeforeEitherJournalOrPositionPublication()=runBlocking {
        val journal=Journal();val runtime=OutdoorRecordingRuntime(OutingStore(journal)){at}
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
        runtime.attachService("service",ticket,id)
        val token=runtime.beginAcquisition("service",ticket,id,1_000,true)!!
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        journal.entered=entered;journal.release=release
        val holding=async(Dispatchers.Default){runtime.hasTrace(id)}
        assertTrue(entered.await(5,TimeUnit.SECONDS))
        val permission=AtomicBoolean(true)
        val pending=async(Dispatchers.Default) {runtime.acceptFromService(token,fix(2_000,45.0),at,null,{2_000}){permission.get()}}
        permission.set(false);release.countDown()
        assertTrue(holding.await());assertFalse(pending.await())
        assertEquals(0,runtime.state.value.samples);assertNull(runtime.position.value.fix)
        assertTrue(runtime.store.loadRecording(id)!!.samples.isEmpty())
        runtime.finish()
    }

    @Test fun anOldServiceFailureOrDestroyFromTheSameServiceCannotInterruptANewRecordingWithTheSameResetTicket()=runBlocking {
        var now=at;val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}
        runtime.start(OutdoorKind.RUN,"Old",null,null,true,true)
        val oldId=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
        runtime.attachService("same-service",ticket,oldId)
        val old=runtime.beginAcquisition("same-service",ticket,oldId,1_000,true)!!
        runtime.finish();now=now.plusSeconds(60)
        runtime.start(OutdoorKind.RUN,"New",null,null,true,true)
        val newId=runtime.state.value.metadata!!.id
        val next=runtime.beginAcquisition("same-service",ticket,newId,60_000_001_000,true)!!
        assertFalse(runtime.failClosedFromService("same-service",OutdoorRecordingWorkScope(ticket,oldId,old),"Old failure"))
        assertFalse(runtime.releaseService("same-service",ticket,oldId,false,"Old destroy"))
        assertFalse(runtime.interruptFromService("same-service",OutdoorRecordingWorkScope(ticket,oldId),"Old permission"))
        assertFalse(runtime.acceptFromService(old,fix(61_000_001_000,46.0),now,null,{61_000_001_000}){true})
        assertTrue(runtime.acceptFromService(next,fix(61_000_001_000,45.0),now.plusSeconds(1),null,{61_000_001_000}){true})
        assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        assertEquals(newId,runtime.state.value.metadata!!.id);assertEquals(45.0,runtime.position.value.fix!!.point.lat,0.0)
        assertTrue(runtime.serviceAttached);assertEquals(1,runtime.state.value.samples)
        runtime.finish()
    }

    @Test fun monotonicSignalGapBreaksDistanceEvenWhenWallClockShowsLessThanThirtySeconds()=runBlocking {
        var now=at;val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id;val ticket=runtime.commandTicket()!!
        runtime.attachService("service",ticket,id)
        val token=runtime.beginAcquisition("service",ticket,id,1_000,true)!!
        runtime.acceptFromService(token,fix(1_000,45.0),now,null,{1_000}){true}
        now=at.plusSeconds(10)
        runtime.acceptFromService(token,fix(10_000_001_000,45.0001),now,null,{10_000_001_000}){true}
        val before=runtime.state.value.report!!
        now=at.plusSeconds(15) // wall clock was corrected backwards during a 35-second monotonic silence
        runtime.acceptFromService(token,fix(45_000_001_000,45.0005),now,null,{45_000_001_000}){true}
        assertEquals(before.distanceM,runtime.state.value.report!!.distanceM,0.0)
        assertEquals(before.movingMs,runtime.state.value.report!!.movingMs)
        assertTrue(runtime.state.value.incomplete)
        assertEquals(1,runtime.store.readMarks(id).count{it.kind==OutingMarkKind.INTERRUPT})
        runtime.finish()
    }
}
