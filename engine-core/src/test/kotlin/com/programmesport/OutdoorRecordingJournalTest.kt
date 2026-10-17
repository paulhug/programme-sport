package com.programmesport

import com.programmesport.outing.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class OutdoorRecordingJournalTest {
    private class Memory : OutingPersistence {
        val data=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {data.getOrPut(id){mutableListOf()}.add(line)}
        override fun lines(id:String)=data[id]?.toList().orEmpty()
        override fun ids()=data.keys.toList()
        override fun delete(id:String)=data.remove(id)!=null
    }
    private val t=1_800_000_000_000L
    private fun at(seconds:Int)=Instant.ofEpochMilli(t+seconds*1000)
    private fun setup():Pair<OutingStore,OutdoorUse.Session> {
        val store=OutingStore(Memory());store.create(OutingMetadata("real",OutdoorKind.WALK,"Marche réelle",t,15000.0,"planned"))
        return store to OutdoorUse.Session("real",OutdoorKind.WALK,15000.0,store).also {it.start(at(0))}
    }
    private fun point(session:OutdoorUse.Session,s:Int,lat:Double,accuracy:Double?=4.0)=session.accept(lat,6.0,at(s),accuracy,null)
    @Test fun pauseWithoutAnyPausedSampleNeverConnectsAcrossThePauseAfterRecovery() {
        val (store,s)=setup();point(s,0,45.0);point(s,10,45.0001);s.pause(at(11));s.resume(at(100))
        point(s,101,45.01);point(s,111,45.0101);s.stop(at(112))
        val live=OutdoorUse.activity(s.summary(),store.readMarks("real"),15000.0)
        val recovered=store.recover("real")!!
        assertEquals(live.recordedM,recovered.distanceM,.001);assertEquals(20_000L,recovered.movingMs)
        assertTrue(recovered.distanceM in 20.0..25.0);assertFalse(RecordingRecovery.Gap.CLIMB_REPLAY_DISAGREES in recovered.gaps)
        assertEquals(112_000L,recovered.elapsedMs);assertEquals(0L,store.loadRecording("real")!!.elapsedMs)
    }
    @Test fun pauseAtTheSameMillisecondAsTheLastSamplePreservesItsAlreadyMeasuredLeg() {
        val (store,s)=setup();point(s,0,45.0);point(s,10,45.0001)
        val before=s.summary().distanceM;s.pause(at(10));s.stop(at(10))
        assertTrue(before in 10.0..13.0);assertEquals(before,store.recover("real")!!.distanceM,.001)
        assertEquals(10_000L,store.recover("real")!!.movingMs)
        assertEquals(2,store.readMarks("real").first {it.kind==OutingMarkKind.PAUSE}.afterSamples)
        val xml=RecordedGpx.write(store.readJournal("real"),store.readMarks("real"))
        assertEquals(1,Regex("<trkseg>").findAll(xml).count())
    }
    @Test fun signalGapRecoversWithANewAnchorAndAddsNoMissingMetres() {
        val (_,s)=setup();point(s,0,45.0);point(s,10,45.0001)
        assertEquals(SampleUse.GAP,point(s,60,45.01).use)
        assertEquals(SampleUse.ACCEPTED,point(s,61,45.02).use)
        point(s,71,45.0201)
        assertTrue(s.summary().distanceM in 20.0..25.0);assertEquals(20_000L,s.summary().movingMs)
    }
    @Test fun stopDuringPauseWritesNoInventedResume() {
        val (store,s)=setup();point(s,0,45.0);point(s,10,45.0001);s.pause(at(11));s.stop(at(80))
        assertEquals(listOf(OutingMarkKind.START,OutingMarkKind.PAUSE,OutingMarkKind.STOP),store.readMarks("real").map {it.kind})
        assertEquals(10_000L,store.recover("real")!!.movingMs);assertEquals(80_000L,store.recover("real")!!.elapsedMs)
    }
    @Test fun measuredActivityIsIndependentOfPlannedDistanceAndAbsentAltitude() {
        val (store,s)=setup();point(s,0,45.0);point(s,10,45.0001);s.stop(at(11))
        val read=store.recover("real")!!;assertTrue(read.distanceM<15);assertEquals(15000.0,store.metadata("real")!!.plannedM!!,.001)
        assertNull(read.ascentM);assertNull(read.instantSpeedMps)
    }
    @Test fun emptyRecordingHasNoPaceSpeedAscentOrSampleDerivedDuration() {
        val (store,s)=setup();s.stop(at(10));val r=store.recover("real")!!
        assertEquals(0L,r.movingMs);assertEquals(0.0,r.distanceM,0.0);assertNull(r.averageSpeedMps);assertNull(r.paceSecondsPerKm);assertNull(r.ascentM)
    }
    @Test fun rejectedSamplesNeverAddDistance() {
        val (_,s)=setup();point(s,0,45.0)
        assertEquals(SampleUse.JUMP,point(s,2,46.0).use)
        assertEquals(SampleUse.LOW_ACCURACY,point(s,3,45.0001,100.0).use)
        assertEquals(SampleUse.LOW_ACCURACY,point(s,4,45.0001,-1.0).use)
        assertEquals(0.0,s.summary().distanceM,0.0)
    }
    @Test fun exportedRealTracePreservesBreaksAndUsesTheExistingSecureReader() {
        val (store,s)=setup();point(s,0,45.0);point(s,10,45.0001);s.pause(at(11));s.resume(at(100));point(s,101,45.01);point(s,111,45.0101);s.stop(at(112))
        val xml=RecordedGpx.write(store.readJournal("real"),store.readMarks("real"))
        assertEquals(2,Regex("<trkseg>").findAll(xml).count());assertFalse(xml.contains("<ele>"))
        val routes=GpxImport.parse(xml.toByteArray(),t);assertEquals(2,routes.single().segments.size)
        assertTrue(routes.single().distanceM<30)
    }
}
