package com.programmesport.adaptive

import android.os.Looper
import com.programmesport.*
import com.programmesport.experience.training.LiveReviewSources
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import kotlinx.coroutines.flow.MutableStateFlow

/** RAM receipt ownership only. Completing a token here does not simulate or assert a journal commit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LiveSheetReceiptMemoryTest {
    private val clock = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(
        Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = ""))), clock.wall, clock)

    @Test fun recreatedOwnerFindsTheOriginalSourceAndPendingTokenRatherThanRebasingOnNewCanonicalData() {
        val memory = LiveSheetReceiptMemory()
        val record = memory.record("opaque", source, "budget", 1)
        val token = requireNotNull(memory.begin(record, 1))
        val changed = SessionReducer.apply(source, Action("pause", source.id, ActionKind.PAUSE, clock.wall, clock.mono, clock.boot))
        val recreated = memory.record("opaque", changed, "budget", 1)
        assertSame(record, recreated)
        assertEquals(source, recreated.source)
        assertTrue(recreated.pending)
        assertFalse(LiveReviewSources.matches(recreated.source, LiveReviewSources.stamp(source), changed, changed))
        memory.complete(token, 1)
        assertTrue(recreated.saved)
        assertFalse(recreated.pending)
        assertTrue(source.actual.isEmpty())
    }

    @Test fun duplicateApplyIsNotAdmittedAndARefusedOperationLeavesAnExplicitRetryAvailable() {
        val memory = LiveSheetReceiptMemory()
        val record = memory.record("opaque", source, "editor", 1)
        val first = requireNotNull(memory.begin(record, 1))
        assertNull(memory.begin(record, 1))
        memory.complete(first, 1, "Source modifiée")
        assertFalse(record.pending); assertFalse(record.saved)
        assertEquals("Source modifiée", record.error)
        val next = requireNotNull(memory.begin(record, 1))
        memory.complete(first, 1)
        assertTrue(record.pending)
        assertFalse(record.saved)
        memory.complete(next, 1)
        assertTrue(record.saved)
    }

    @Test fun cancelAndDataReplacementRetireLateReceiptsWithoutArmingAnotherSheet() {
        val memory = LiveSheetReceiptMemory()
        val discarded = memory.record("old", source, "editor", 1)
        val old = requireNotNull(memory.begin(discarded, 1))
        memory.retire(discarded)
        val fresh = memory.record("new", source, "editor", 1)
        memory.complete(old, 1)
        assertFalse(fresh.saved); assertFalse(fresh.pending)
        val active = requireNotNull(memory.begin(fresh, 1))
        val replaced = memory.record("new", source, "editor", 2)
        memory.complete(active, 2)
        assertFalse(replaced.saved); assertFalse(replaced.pending)
        assertNotSame(fresh, replaced)
    }

    @Test fun anOpaqueRestoredKeyDoesNotTransferAReceiptToAnotherSessionOrOperation() {
        val memory = LiveSheetReceiptMemory()
        val record = memory.record("opaque", source, "budget", 1)
        val receipt = LiveSheetReceipt(memory, record, { 1 }, {})
        assertTrue(receipt.belongs(source, "budget"))
        assertFalse(receipt.belongs(source.copy(id = "another-session"), "budget"))
        assertFalse(receipt.belongs(source, "editor"))
    }

    @Test fun anErasureEpochClearsHiddenPrivateRecordsBeforeAnotherSheetIsOpened() {
        val memory = LiveSheetReceiptMemory()
        val epoch = MutableStateFlow(1L)
        memory.bindEpoch(epoch)
        memory.record("opaque", source, "budget", 1)
        assertEquals(1, ReflectionHelpers.getField<Map<*, *>>(memory, "records").size)
        epoch.value = 2
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(ReflectionHelpers.getField<Map<*, *>>(memory, "records").isEmpty())
    }
}
