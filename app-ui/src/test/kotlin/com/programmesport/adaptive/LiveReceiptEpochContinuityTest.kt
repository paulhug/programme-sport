package com.programmesport.adaptive

import android.os.Looper
import com.programmesport.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** SDK written only. Real memory/receipt API; no token completion claims a journal commit. Compatible with isolated24d3. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LiveReceiptEpochContinuityTest {
    private val clock = BenchmarkClock(1800000000000, 1000, "SYNTHETIC-receipt")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(
        Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = ""))), clock.wall, clock)
    private fun records(memory: LiveSheetReceiptMemory) = ReflectionHelpers.getField<Map<String, LiveSheetReceiptMemory.Record>>(memory, "records")

    @Test fun aDelayedOlderRenderDoesNotEraseTheCurrentPendingReceiptOrMakeItsPlaceholderActionable() {
        val memory = LiveSheetReceiptMemory()
        val flow = MutableStateFlow(2L)
        memory.bindEpoch(flow)
        val fresh = memory.record("opaque", source, "budget", 2)
        val token = requireNotNull(memory.begin(fresh, 2))
        val old = memory.record("opaque", source, "budget", 1)
        assertNotSame(fresh, old)
        assertNull(memory.find("opaque", 1))
        assertSame(fresh, memory.find("opaque", 2))
        assertSame(fresh, records(memory)["opaque"])
        var replacements = 0
        val placeholder = LiveSheetReceipt(memory, old, { flow.value }, { replacements++ })
        assertFalse(placeholder.belongs(source, "budget"))
        assertNull(placeholder.begin())
        placeholder.retire()
        assertEquals(0, replacements)
        assertSame(fresh, records(memory)["opaque"])
        memory.complete(token, 2)
        assertTrue(fresh.saved); assertFalse(fresh.pending)
        assertTrue(source.actual.isEmpty())
    }

    @Test fun newFlowEvenAtSameNumericEpochInvalidatesOldOwnerAndAnotherVmMayRestartAtZero() {
        val memory = LiveSheetReceiptMemory()
        val first = MutableStateFlow(12L)
        memory.bindEpoch(first)
        val prior = memory.record("opaque", source, "budget", 12)
        val oldToken = requireNotNull(memory.begin(prior, 12))
        var replacements = 0
        val oldReceipt = LiveSheetReceipt(memory, prior, { first.value }, { replacements++ })
        val second = MutableStateFlow(12L)
        memory.bindEpoch(second)
        val fresh = memory.record("opaque", source, "budget", 12)
        assertNotSame(prior, fresh)
        oldReceipt.saved(oldToken); oldReceipt.failed(oldToken, "old refusal"); oldReceipt.retire()
        assertFalse(oldReceipt.belongs(source, "budget"))
        assertFalse(fresh.saved); assertNull(fresh.error); assertEquals(0, replacements)
        assertSame(fresh, records(memory)["opaque"])
        val third = MutableStateFlow(0L)
        memory.bindEpoch(third)
        val restarted = memory.record("opaque", source, "budget", 0)
        assertNotSame(fresh, restarted)
        val receipt = LiveSheetReceipt(memory, restarted, { third.value }, {})
        assertTrue(receipt.belongs(source, "budget")); assertNotNull(receipt.begin())
        assertTrue(source.actual.isEmpty())
    }

    @Test fun callbackReadsFreshEpochEvenBeforeItsCacheObserverCanProcessTheReplacement() {
        val memory = LiveSheetReceiptMemory()
        val flow = MutableStateFlow(1L)
        memory.bindEpoch(flow)
        val record = memory.record("opaque", source, "budget", 1)
        val token = requireNotNull(memory.begin(record, 1))
        var replacements = 0
        val receipt = LiveSheetReceipt(memory, record, { flow.value }, { replacements++ })
        // Isolate callback freshness from the observer: the old record deliberately remains cached.
        ReflectionHelpers.getField<Job>(memory, "epochJob").cancel()
        flow.value = 2
        assertSame(record, records(memory)["opaque"])
        assertFalse(receipt.belongs(source, "budget")); assertNull(receipt.begin())
        receipt.saved(token); receipt.failed(token, "late old refusal"); receipt.retire()
        assertFalse(record.saved); assertNull(record.error); assertEquals(0, replacements)
        assertSame(record, records(memory)["opaque"])
    }

    @Test fun repeatedOldRetirementCannotRotateTheKeyOrAcknowledgeTheNextReviewAndSameFlowRebindKeepsIt() {
        val memory = LiveSheetReceiptMemory()
        val flow = MutableStateFlow(1L)
        memory.bindEpoch(flow)
        val prior = memory.record("opaque", source, "editor", 1)
        val oldToken = requireNotNull(memory.begin(prior, 1))
        var replacements = 0
        val old = LiveSheetReceipt(memory, prior, { flow.value }, { replacements++ })
        old.retire()
        assertEquals(1, replacements)
        val fresh = memory.record("opaque", source, "editor", 1)
        val token = requireNotNull(memory.begin(fresh, 1))
        memory.bindEpoch(flow)
        shadowOf(Looper.getMainLooper()).idle()
        old.retire(); old.saved(oldToken)
        assertEquals(1, replacements)
        assertSame(fresh, records(memory)["opaque"])
        assertTrue(fresh.pending); assertFalse(fresh.saved)
        memory.complete(token, 1)
        assertTrue(fresh.saved)
    }
}
