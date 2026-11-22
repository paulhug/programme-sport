package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Only the actual journal snapshot's asynchronous boundary is held; importer and synchronizer are real. */
class HealthImporterPublicationRevocationTest {
    private val categories = setOf(HealthCategory.WEIGHT)
    private val window = HealthWindow(0, 10_000, "UTC")
    private fun record() = HealthImport.observation(HealthCategory.WEIGHT, "record/weight", "weight",
        80.0, "kg", 5_000, "UTC", "SYNTHETIC source", 5_000)
    private class Store(initial: HealthSyncState) : HealthSyncStore {
        var checkpoint = HealthSyncCheckpoint("0", initial)
        override suspend fun load() = checkpoint
        override suspend fun save(expectedRevision: String, state: HealthSyncState): HealthSyncCheckpoint {
            check(expectedRevision == checkpoint.revision)
            return HealthSyncCheckpoint((checkpoint.revision.toInt() + 1).toString(), state).also { checkpoint = it }
        }
        override suspend fun clear() { checkpoint = HealthSyncCheckpoint("cleared", HealthSyncState()) }
    }
    private inner class Gateway : HealthGateway {
        @Volatile var granted = categories
        override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, granted)
        override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) = HealthReadResult(listOf(record()))
        override suspend fun changesToken(category: HealthCategory) = "initial"
        override suspend fun changes(category: HealthCategory, token: String, window: HealthWindow,
            knownSources: Set<String>) = HealthChangesPage(emptyList(), "after", false)
        override suspend fun disconnect() { granted = emptySet() }
    }
    private fun scenario(sync: Boolean, refresh: Boolean, revoke: Boolean) = runBlocking {
        val gateway = Gateway()
        val store = Store(if (refresh) HealthSyncState(records = listOf(record()), selected = categories,
            window = window, checkedAt = window.until) else HealthSyncState())
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var snapshots = 0
        var commits = 0
        val importer = HealthImporter(gateway, {
            snapshots++
            if (snapshots == if (sync && !refresh) 2 else 1) {
                entered.complete(Unit)
                release.await()
            }
            HealthJournalSnapshot(emptyList())
        }, { _, _ -> ++commits }, if (sync) HealthSynchronizer(gateway, store) else null)
        val reading = async(Dispatchers.Default) {
            if (refresh) importer.refresh() else importer.read(categories, window)
        }
        try {
            withTimeout(5_000) { entered.await() }
            assertTrue(importer.state.value.busy)
            assertEquals(0, commits)
            if (revoke) gateway.granted = emptySet()
            release.complete(Unit)
            withTimeout(5_000) { reading.await() }
            assertFalse(importer.state.value.busy)
            assertEquals(0, commits)
            if (revoke) {
                assertNull("An access check before the suspended snapshot cannot authorize this late preview", importer.state.value.review)
                assertTrue(importer.state.value.error)
                assertTrue(importer.state.value.access!!.granted.isEmpty())
                if (sync) assertTrue(store.checkpoint.state.records.isEmpty())
            } else {
                assertFalse(importer.state.value.error)
                assertEquals(1, importer.state.value.review!!.records.size)
            }
        } finally { release.complete(Unit); reading.cancelAndJoin() }
    }
    @Test fun revocationDuringFinalJournalSnapshotCannotPublishTheCollectedPreview() {
        scenario(sync = true, refresh = false, revoke = true)
        scenario(sync = false, refresh = false, revoke = true)
    }
    @Test fun revocationWhileRebuildingPendingPreviewPurgesItBeforePublication() =
        scenario(sync = true, refresh = true, revoke = true)
    @Test fun unchangedAccessStillPublishesTheReadAndResumablePreviewsWithoutCommitting() {
        scenario(sync = true, refresh = false, revoke = false)
        scenario(sync = false, refresh = false, revoke = false)
        scenario(sync = true, refresh = true, revoke = false)
    }
}
