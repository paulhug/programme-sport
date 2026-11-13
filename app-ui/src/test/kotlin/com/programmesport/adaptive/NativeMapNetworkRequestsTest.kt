package com.programmesport.adaptive

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeMapNetworkRequestsTest {
    @Test fun concurrentSdkAttemptsAreCountedExactlyWithoutResettingTheProcessTotal() {
        val before = NativeMapNetworkRequests.snapshot()
        val workers = List(8) { Thread { repeat(1000) { NativeMapNetworkRequests.started() } } }
        workers.forEach { it.start() }
        workers.forEach { it.join() }
        assertEquals(before + 8000L, NativeMapNetworkRequests.snapshot())
        assertEquals(before + 8000L, NativeMapNetworkRequests.snapshot())
    }
}
