package com.programmesport

import com.programmesport.outing.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class OutdoorAcquisitionContinuityTest {
    private class Journal:OutingPersistence {
        val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String){rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private val start=Instant.parse("2026-11-13T10:00:00Z")
    @Test fun sourceInterruptionInsideThirtySecondsKeepsAllRawPointsButCutsLiveRecoveryAndMapDistance() {
        val store=OutingStore(Journal())
        store.create(OutingMetadata("source",OutdoorKind.RUN,"Synthetic",start.toEpochMilli()))
        val live=OutdoorUse.Session("source",OutdoorKind.RUN,null,store);live.start(start)
        live.accept(45.0,6.0,start,4.0,100.0)
        live.accept(45.0001,6.0,start.plusSeconds(10),4.0,101.0)
        val before=live.metrics()
        val mark=live.interruptAcquisition(start.plusSeconds(12))
        assertEquals(OutingMark(OutingMarkKind.INTERRUPT,start.plusSeconds(12).toEpochMilli(),2),mark)
        assertEquals(RecorderPhase.RECORDING,live.phase)
        assertNull(live.metrics().instantSpeedMps)
        assertEquals(SampleUse.ACCEPTED,live.accept(45.0005,6.0,start.plusSeconds(15),4.0,150.0).use)
        assertEquals(before.distanceM,live.metrics().distanceM,0.0)
        assertEquals(before.movingMs,live.metrics().movingMs)
        live.accept(45.0006,6.0,start.plusSeconds(20),4.0,151.0)
        assertTrue(live.metrics().distanceM-before.distanceM in 10.0..13.0)
        live.stop(start.plusSeconds(21))
        val saved=store.loadRecording("source")!!;val marks=store.readMarks("source")
        assertEquals(4,saved.samples.size)
        assertEquals(listOf(SampleUse.ACCEPTED,SampleUse.ACCEPTED,SampleUse.ACCEPTED,SampleUse.ACCEPTED),saved.samples.map{it.use})
        assertEquals(live.metrics().distanceM,RecordingRecovery.from(saved,marks).distanceM,0.0)
        val legs=MeasuredTrace.legs(saved.samples,marks)
        assertEquals(listOf(2,2),legs.map{it.size})
        assertEquals(45.0001,legs[0].last().lat,0.0);assertEquals(45.0005,legs[1].first().lat,0.0)
    }

    @Test fun aBrokenAnchorCannotAdmitAnOlderWallTimeAndRawRejectionDoesNotConsumeTheNewAnchor() {
        val live=ActivityRecorder("source",OutdoorKind.RUN);live.start(start)
        assertEquals(SampleUse.OUT_OF_ORDER,live.accept(45.0,6.0,start.minusSeconds(1),4.0,null).use)
        live.accept(45.0,6.0,start,4.0,null)
        live.accept(45.0001,6.0,start.plusSeconds(10),4.0,null)
        val before=live.metrics()
        live.breakContinuity()
        assertEquals(SampleUse.OUT_OF_ORDER,live.accept(45.0005,6.0,start.plusSeconds(5),4.0,null).use)
        assertEquals(before.distanceM,live.metrics().distanceM,0.0)
        assertEquals(SampleUse.ACCEPTED,live.accept(45.0005,6.0,start.plusSeconds(12),4.0,null).use)
        assertEquals(before.distanceM,live.metrics().distanceM,0.0)
        live.accept(45.0006,6.0,start.plusSeconds(17),4.0,null)
        assertEquals(6,live.summary().samples.size)
        assertEquals(2,live.summary().samples.count{it.use==SampleUse.OUT_OF_ORDER})
        assertEquals(before.movingMs+5_000,live.metrics().movingMs)
    }
}
