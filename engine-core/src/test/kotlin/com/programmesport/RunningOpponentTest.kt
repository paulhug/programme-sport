package com.programmesport

import com.programmesport.outing.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class RunningOpponentTest {
    private val start = 1_800_000_000_000L
    private val origin = GeoPoint(48.0, 2.0)
    private fun trace(id: String, secondsPerPoint: Int = 5, bearing: Double = 90.0, points: Int = 20): RecordingSummary {
        val recorder = ActivityRecorder(id, OutdoorKind.RUN)
        recorder.start(Instant.ofEpochMilli(start))
        (0..points).forEach { n ->
            val p = RouteMath.destination(origin, n * 10.0, bearing)
            recorder.accept(p.lat, p.lon, Instant.ofEpochMilli(start + n * secondsPerPoint * 1000L), 3.0, 50.0)
        }
        recorder.stop(Instant.ofEpochMilli(start + points * secondsPerPoint * 1000L))
        return recorder.summary()
    }
    private fun marks(seconds: Int = 100) = listOf(OutingMark(OutingMarkKind.START, start), OutingMark(OutingMarkKind.STOP, start + seconds * 1000))
    @Test fun regularTargetUsesMeasuredDistanceAndElapsedTimeAndKeepsItsFinishedReading() {
        val s = trace("live")
        val intent = RunningOpponent("live", 1000.0, 500)
        val reading = RunningOpponentEngine.read(intent, s, marks(), start + 10_000_000)
        assertEquals(0, reading.deltaSeconds)
        assertEquals(500, reading.targetPace)
        assertEquals(s.distanceM, reading.passageM!!, .01)
    }
    @Test fun previousPerformanceNeedsTheSameMeasuredCourseAndAdmissibleSamples() {
        val past = trace("past")
        val current = trace("live", 6)
        val intent = RunningOpponent("live", referenceId = "past")
        val r = RunningOpponentEngine.read(intent, current, marks(120), start + 120_000, past, marks())
        assertEquals(20, r.deltaSeconds)
        assertNull(RunningOpponentEngine.read(intent, current, marks(120), start + 120_000,
            trace("past", bearing = 0.0), marks()).deltaSeconds)
        assertNull(RunningOpponentEngine.read(intent, current, marks(120), start + 120_000).deltaSeconds)
        val gap = current.copy(samples = current.samples.mapIndexed { n, p -> if (n == 10) p.copy(use = SampleUse.GAP) else p })
        assertNull(RunningOpponentEngine.read(intent, gap, marks(120), start + 120_000, past, marks()).deltaSeconds)
    }
    @Test fun pauseInterruptionAndStaleLocationNeverAnnounceALead() {
        val current = trace("live")
        val intent = RunningOpponent("live", 1000.0, 500)
        assertNull(RunningOpponentEngine.read(intent, current.copy(phase = RecorderPhase.PAUSED), marks(), start + 100_000).deltaSeconds)
        assertNull(RunningOpponentEngine.read(intent, current.copy(phase = RecorderPhase.RECORDING), marks(), start + 111_000).deltaSeconds)
        assertNull(RunningOpponentEngine.read(intent, current, marks() + OutingMark(OutingMarkKind.INTERRUPT, start + 10_000), start + 100_000).deltaSeconds)
        assertFalse(RunningOpponentEngine.valid(RunningOpponent("live", Double.NaN, 500)))
        assertFalse(RunningOpponentEngine.valid(RunningOpponent("live", referenceId = "live")))
    }
    @Test fun kilometrePassagesUseRealSamplesAndFinishingNeverInterpolatesTheExactTargetTime() {
        val current=trace("long",points=220)
        val result=RunningOpponentEngine.read(RunningOpponent("long",10_000.0,5000),current,marks(1100),start+1_100_000)
        assertEquals(listOf(1,2),result.passages.map { it.kilometre })
        result.passages.forEach { passage ->
            assertTrue(passage.measuredM >= passage.kilometre*1000)
            assertTrue(current.samples.any { (it.timeMs-start)/1000==passage.elapsedSeconds.toLong() })
        }
        val finish=RunningOpponentEngine.read(RunningOpponent("long",1000.0,500),current,marks(1100),start+1_100_000)
        assertNull(finish.deltaSeconds)
        assertTrue(finish.message.contains("n’est pas interpolé"))
        assertEquals(2,finish.passages.size)
        assertFalse(RunningOpponentEngine.valid(RunningOpponent("bad",100_000.0,60)))
    }

    @Test fun resumedRecordingIgnoresPausedPositionsButStillCountsThePauseInElapsedTime() {
        val recorder=ActivityRecorder("paused-run",OutdoorKind.RUN)
        recorder.start(Instant.ofEpochMilli(start))
        fun accept(n:Int,seconds:Int) {
            val p=RouteMath.destination(origin,n*10.0,90.0)
            recorder.accept(p.lat,p.lon,Instant.ofEpochMilli(start+seconds*1000L),3.0,50.0)
        }
        (0..20).forEach { accept(it,it*5) }
        recorder.pause(Instant.ofEpochMilli(start+100_001))
        accept(20,103)
        assertEquals(SampleUse.PAUSED,recorder.summary().samples.last().use)
        recorder.resume(Instant.ofEpochMilli(start+110_000))
        accept(21,115);accept(22,120)
        val summary=recorder.summary()
        val marks=listOf(OutingMark(OutingMarkKind.START,start),
            OutingMark(OutingMarkKind.PAUSE,start+100_001,afterSamples=21),
            OutingMark(OutingMarkKind.RESUME,start+110_000,afterSamples=22))
        val reading=RunningOpponentEngine.read(RunningOpponent(summary.id,1000.0,500),summary,marks,start+120_000)
        assertNotNull(reading.deltaSeconds)
        assertEquals(15,reading.deltaSeconds)
        assertEquals(summary.distanceM,reading.passageM!!,.01)
        assertEquals(reading,RunningOpponentEngine.read(RunningOpponent(summary.id,1000.0,500),
            summary,marks.map { it.copy(afterSamples=null) },start+120_000))
    }

    @Test fun aDenseStationaryReferenceIsAmbiguousInsteadOfRepeatedlyScanningThousandsOfPoints() {
        val base=trace("past")
        val last=base.samples.last()
        val past=base.copy(samples=base.samples+(1..10_000).map { n ->
            last.copy(timeMs=last.timeMs+n*5000L,use=SampleUse.STILL)
        })
        val current=trace("live")
        val reading=RunningOpponentEngine.read(RunningOpponent(current.id,referenceId=past.id),
            current,marks(),start+100_000,past,marks(50_100))
        assertNull(reading.deltaSeconds)
        assertTrue(reading.message.contains("ambigu"))
    }
}
