package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class GuidanceOutputGenerationTest {
    @Test fun queuedCueCannotEscapePauseOrTerminalStop() {
        val fence = GuidanceOutputGeneration()
        val old = fence.capture()
        val pause = fence.invalidate(false)
        val stop = fence.invalidate(true)
        val calls = mutableListOf<String>()
        fence.deliver(old, { calls += "stop:$it" }) { calls += "stale cue" }
        fence.deliver(pause, { calls += "stop:$it" })
        fence.deliver(stop, { calls += "stop:$it" })
        assertEquals(listOf("stop:true"), calls)
    }

    @Test fun newCueAppliesPendingCleanupOnceAndLateCleanupCannotStopIt() {
        val fence = GuidanceOutputGeneration()
        val terminal = fence.invalidate(true)
        val resumed = fence.invalidate(false)
        val calls = mutableListOf<String>()
        // Main receives a fresh instruction before the previously queued cleanup runnable.
        fence.deliver(fence.capture(), { calls += "stop:$it" }) { calls += "fresh cue" }
        fence.deliver(terminal, { calls += "late terminal" })
        fence.deliver(resumed, { calls += "duplicate cleanup" })
        assertEquals(listOf("stop:true", "fresh cue"), calls)
        val laterPause = fence.invalidate(false)
        fence.deliver(laterPause, { calls += "stop:$it" })
        assertEquals("stop:false", calls.last())
    }
}
