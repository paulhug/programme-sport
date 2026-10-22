package com.programmesport.adaptive
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorRecordingBindingTest {
    private val meta = OutingMetadata("SYNTHETIC", OutdoorKind.WALK, "SYNTHETIC", 1L, plannedM = 15000.0)
    @Test fun permissionInterruptionUsesTheExactRuntimeNoticeWithoutStartingAnotherRecorder() {
        val view = OutdoorRecordedView(meta, OutdoorRecordingPhase.INTERRUPTED, lastMeasureAt = 1234)
        val card = OutingNotification.Card(OutingNotification.Kind.PERMISSION_REVOKED, "SYNTHETIC", null, emptyList(), meta.id)
        val input = outingRecordingInput(view, card, null)
        assertEquals(OutingNoticeKind2027.PERMISSION_REVOKED, input.notice)
        assertEquals(1234L, input.lastMeasureUtcMillis)
        assertNull(input.measuredM)
        assertTrue(OutingRecording.line(input, 2000, java.time.ZoneId.of("UTC"))!!.textFr.contains("Autorisation"))
    }
    @Test fun anOldNoticeAndThePlannedDistanceNeverBecomeCurrentFacts() {
        val view = OutdoorRecordedView(meta, OutdoorRecordingPhase.RECORDING)
        val card = OutingNotification.Card(OutingNotification.Kind.SIGNAL_LOST, "SYNTHETIC", null, emptyList(), "other")
        val input = outingRecordingInput(view, card, null)
        assertNull(input.notice); assertNull(input.measuredM); assertNull(input.elapsedMs)
    }
    @Test fun theBarAndPageUseTheNotificationsActualDistanceAdmissibility() {
        fun view(distance: Double, movingMs: Long, samples: Int) = OutdoorRecordedView(meta, OutdoorRecordingPhase.RECORDING,
            RecordingRecovery.Report(meta.id, distance, movingMs, null, null, null, null, null, null, null, emptySet()), samples)
        listOf(view(0.0, 0, 2), view(42.0, 0, 2), view(42.0, 1000, 1), view(Double.NaN, 1000, 2)).forEach { insufficient ->
            assertNull(outingRecordingInput(insufficient, null, null).measuredM)
        }
        val actual = view(42.0, 1000, 2)
        assertEquals(42.0, outingRecordingInput(actual, null, null).measuredM!!, 0.0)
        assertEquals(15000.0, actual.metadata!!.plannedM!!, 0.0)
    }
}
