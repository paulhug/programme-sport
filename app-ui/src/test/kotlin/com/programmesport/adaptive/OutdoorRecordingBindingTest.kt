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
}
