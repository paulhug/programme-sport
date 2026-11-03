package com.programmesport.adaptive

import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

/** Native ownership includes a concurrent cancel JNI call, even after the terminal callback. */
class NativeChatStopQuiescenceTest {
    @Test fun terminalCallbackDoesNotReleaseOwnerWhileCancellationIsStillRunning() {
        val stop = NativeChatStop()
        val stream = NativeChatStream(stop) {}
        val cancelling = CountDownLatch(1)
        val release = CountDownLatch(1)
        stop.attach {
            cancelling.countDown()
            check(release.await(5, TimeUnit.SECONDS))
        }
        val caller = thread(name = "synthetic-native-cancel") { stop.request() }
        try {
            assertTrue(cancelling.await(2, TimeUnit.SECONDS))
            stream.complete(CancellationException("SYNTHETIC terminal callback"))
            assertFalse("the owner must remain quarantined until cancel JNI returns", stream.await(50))
        } finally {
            release.countDown()
            caller.join(2000)
        }
        assertFalse(caller.isAlive)
        assertTrue(stream.await(100))
        assertTrue(stream.stopped)
        assertNull(stream.failure)
    }

    @Test fun cancellationFailureAfterItsTerminalCallbackIsNotReportedAsSuccess() {
        val stop = NativeChatStop()
        val stream = NativeChatStream(stop) {}
        val failure = IllegalStateException("SYNTHETIC cancel JNI failure after terminal")
        stop.attach {
            stream.complete(CancellationException("SYNTHETIC synchronous terminal callback"))
            throw failure
        }
        stop.request()
        assertTrue(stream.await(100))
        assertFalse(stream.stopped)
        assertSame(failure, stream.failure)
    }

    @Test fun abandonmentSharesOneCancellationWithoutClaimingVoluntaryStop() {
        val stop = NativeChatStop()
        val stream = NativeChatStream(stop) {}
        val cancellation = CancellationException("SYNTHETIC abandoned generation")
        var calls = 0
        stop.abandon()
        stop.attach { calls++; stream.complete(cancellation) }
        stop.abandon()
        assertTrue(stream.await(100))
        assertEquals(1, calls)
        assertFalse(stop.requested)
        assertFalse(stream.stopped)
        assertSame(cancellation, stream.failure)
    }
}
