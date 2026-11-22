package com.programmesport

import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Pure lifetime proofs, no substitute journal owner, key, file permissions or Room. */
class JournalRestoreFinalizationTest {
    private val receipt = JournalRestoreReceipt(AutomaticJournalBackup("synthetic", 7, 3), 2)

    @Test fun successfulClosePreservesTheCommittedReceipt() = runBlocking {
        var closes = 0
        val actual = finalizingJournalRestore(Closeable { closes++ }) { receipt }
        assertSame(receipt, actual); assertEquals(1, closes)
        assertFalse(actual.temporaryCleanupIncomplete)
    }

    @Test fun cleanupFailureAfterCommitIsExplicitAndNeverReportedAsARejectedRestore() = runBlocking {
        val actual = finalizingJournalRestore(Closeable { throw IOException("synthetic-close") }) { receipt }
        assertEquals(receipt.automaticBackup, actual.automaticBackup)
        assertEquals(2, actual.restoredEntryCount); assertTrue(actual.temporaryCleanupIncomplete)
    }

    @Test fun preCommitFailureRemainsPrimaryWhenCleanupAlsoFails() = runBlocking {
        val original = IllegalArgumentException("synthetic-admission")
        try {
            finalizingJournalRestore(Closeable { throw IOException("synthetic-close") }) { throw original }
            fail("Admission must fail")
        } catch (actual: IllegalArgumentException) {
            assertSame(original, actual); assertEquals("synthetic-close", actual.suppressed.single().message)
        }
    }

    @Test fun originalCallerCancellationStillStopsWorkBeforeTheLastWrite() = runBlocking {
        val error = AtomicReference<Throwable>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            val original = currentCoroutineContext().job
            try {
                committingJournalRestore { checkActive ->
                    withContext(Dispatchers.IO) { original.cancel(); checkActive(); fail("Cancelled write admitted") }
                }
            } catch (failure: Throwable) { error.set(failure) }
        }
        job.join(); assertTrue(error.get() is CancellationException)
    }

    @Test fun cancellationAfterTheLastWriteDoesNotDiscardTheCommittedReceipt() = runBlocking {
        val actual = AtomicReference<JournalRestoreReceipt>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            val original = currentCoroutineContext().job
            actual.set(committingJournalRestore {
                withContext(Dispatchers.IO) {
                    // Models cancellation after the last explicitly checked write. There
                    // is deliberately no subsequent cancellation check after commit.
                    original.cancel(); receipt
                }
            })
        }
        job.join(); assertSame(receipt, actual.get())
    }

    @Test fun failedPreviewCloseStillInvalidatesAndReleasesExactlyOnce() {
        var releases = 0
        val fingerprint = byteArrayOf(1, 2, 3)
        val delegate = object : AbstractList<Entry>(), Closeable {
            override val size = 0
            override fun get(index: Int): Entry = error("empty")
            override fun close() { throw IOException("synthetic-close") }
        }
        val entries = PreparedAutomaticJournalEntries("synthetic", "synthetic", fingerprint, delegate) { releases++ }
        assertThrows(IOException::class.java) { entries.close() }
        assertTrue(entries.closed); assertArrayEquals(byteArrayOf(0, 0, 0), fingerprint)
        assertEquals(1, releases); entries.close(); assertEquals(1, releases)
        assertThrows(IllegalStateException::class.java) { entries[0] }
    }

    @Test fun fatalCleanupErrorIsNotConvertedToAReceipt() = runBlocking {
        val fatal = LinkageError("synthetic-fatal")
        try {
            finalizingJournalRestore(Closeable { throw fatal }) { receipt }
            fail("Fatal errors must propagate")
        } catch (actual: LinkageError) { assertSame(fatal, actual) }
    }
}
