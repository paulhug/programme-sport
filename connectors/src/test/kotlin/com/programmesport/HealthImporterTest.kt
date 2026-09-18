package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class HealthImporterTest {
    private val window = HealthWindow(0, 10000, "UTC")
    private val categories = setOf(HealthCategory.WEIGHT)

    private fun record() =
        HealthImport.observation(
            HealthCategory.WEIGHT,
            "record/weight",
            "weight",
            80.0,
            "kg",
            5000,
            "UTC",
            "test",
            5000,
        )

    private class Fake : HealthGateway {
        var granted = setOf(HealthCategory.WEIGHT)
        var reads = 0
        var read: suspend () -> HealthReadResult = { HealthReadResult(emptyList()) }

        override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, granted)

        override suspend fun read(
            categories: Set<HealthCategory>,
            window: HealthWindow,
        ): HealthReadResult {
            reads++
            return read()
        }

        override suspend fun disconnect() {
            granted = emptySet()
        }
    }

    @Test
    fun noReadOccursOnRefreshAndDeniedPermissionBlocksRead() = runBlocking {
        val gateway = Fake()
        var commits = 0
        val importer =
            HealthImporter(gateway, { HealthJournalSnapshot(emptyList()) }, { _, _ -> ++commits })
        importer.refresh()
        assertEquals(0, gateway.reads)
        gateway.granted = emptySet()
        importer.read(categories, window)
        assertEquals(0, gateway.reads)
        assertEquals(0, commits)
        assertTrue(importer.state.value.error)
        assertNull(importer.state.value.review)
    }

    @Test
    fun previewNeverWritesAndRevocationBeforeCommitPreventsAllWrites() = runBlocking {
        val gateway = Fake().apply { read = { HealthReadResult(listOf(record())) } }
        var commits = 0
        val importer =
            HealthImporter(gateway, { HealthJournalSnapshot(emptyList()) }, { _, _ -> ++commits })
        importer.read(categories, window)
        assertNotNull(importer.state.value.review)
        assertEquals(0, commits)
        val choices = HealthImport.defaults(importer.state.value.review!!)
        gateway.granted = emptySet()
        importer.confirm(choices)
        assertEquals(0, commits)
        assertNull(importer.state.value.review)
        assertTrue(importer.state.value.message!!.contains("Autorisation"))
    }

    @Test
    fun revocationDuringReadAndOutOfScopeResponsesNeverProduceAPreview() = runBlocking {
        for (scenario in listOf("revoked", "wrong-category")) {
            val gateway = Fake()
            gateway.read = {
                if (scenario == "revoked") gateway.granted = emptySet()
                HealthReadResult(
                    listOf(
                        if (scenario == "wrong-category")
                            record().copy(category = HealthCategory.HRV)
                        else record()
                    )
                )
            }
            val importer =
                HealthImporter(
                    gateway,
                    { HealthJournalSnapshot(emptyList()) },
                    { _, _ -> error("Must not write") },
                )
            importer.read(categories, window)
            assertNull(importer.state.value.review)
            assertTrue(importer.state.value.error)
        }
    }

    @Test
    fun successfulConfirmationConsumesPreviewAndDisconnectKeepsTheJournal() = runBlocking {
        val gateway = Fake().apply { read = { HealthReadResult(listOf(record())) } }
        var commits = 0
        val importer =
            HealthImporter(gateway, { HealthJournalSnapshot(emptyList()) }, { _, _ -> ++commits })
        importer.read(categories, window)
        importer.confirm(HealthImport.defaults(importer.state.value.review!!))
        assertEquals(1, commits)
        assertNull(importer.state.value.review)
        importer.confirm(mapOf(record().entity to HealthImportChoice(HealthImportAction.IMPORT)))
        assertEquals(1, commits)
        importer.disconnect()
        assertTrue(importer.state.value.access!!.granted.isEmpty())
        assertEquals(1, commits)
    }

    @Test
    fun absentRecordsDoNotCreateZeroAndProviderErrorsAreSanitized() = runBlocking {
        val gateway = Fake()
        val importer =
            HealthImporter(
                gateway,
                { HealthJournalSnapshot(emptyList()) },
                { _, _ -> error("Must not write") },
            )
        importer.read(categories, window)
        assertTrue(importer.state.value.review!!.records.isEmpty())
        assertTrue(importer.state.value.message!!.contains("Aucune valeur"))
        gateway.read = { error("private-payload-weight=99") }
        importer.read(categories, window)
        assertFalse(importer.state.value.message!!.contains("private-payload"))
        assertNull(importer.state.value.review)
    }

    @Test
    fun concurrentReadsAreIgnoredAndCancellationReleasesTheGate() = runBlocking {
        val gateway = Fake()
        val entered = CompletableDeferred<Unit>()
        gateway.read = {
            entered.complete(Unit)
            awaitCancellation()
        }
        val importer =
            HealthImporter(gateway, { HealthJournalSnapshot(emptyList()) }, { _, _ -> 0 })
        val running = launch { importer.read(categories, window) }
        entered.await()
        importer.read(categories, window)
        assertEquals(1, gateway.reads)
        running.cancelAndJoin()
        assertFalse(importer.state.value.busy)
        gateway.read = { HealthReadResult(emptyList()) }
        importer.read(categories, window)
        assertEquals(2, gateway.reads)
        assertNotNull(importer.state.value.review)
    }

    @Test
    fun paginationAcceptsEmptyTerminatorAndRejectsCyclesAndOversizedReads() = runBlocking {
        var calls = 0
        assertEquals(
            listOf(1, 2),
            healthPages<Int> { token ->
                calls++
                if (token == null) listOf(1) to "next" else listOf(2) to ""
            },
        )
        assertEquals(2, calls)
        try {
            healthPages<Int> { listOf(1) to "cycle" }
            fail("Repeated token accepted")
        } catch (_: IllegalArgumentException) {}
        try {
            healthPages<Int> { List(5001) { it } to null }
            fail("Oversized page accepted")
        } catch (_: IllegalArgumentException) {}
    }
}
