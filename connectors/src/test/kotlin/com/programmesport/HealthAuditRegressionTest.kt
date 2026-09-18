package com.programmesport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthAuditRegressionTest {
    private val now = 1_789_646_400_000L
    private val category = HealthCategory.WEIGHT
    private val item =
        HealthImport.observation(
            category,
            "record/audit-weight",
            "weight",
            80.0,
            "kg",
            now - 1000,
            "UTC",
            "scale",
            now,
        )

    private class Store : HealthSyncStore {
        var value = HealthSyncCheckpoint("0", HealthSyncState())
        var writes = 0

        override suspend fun load() = value

        override suspend fun save(
            expectedRevision: String,
            state: HealthSyncState,
        ): HealthSyncCheckpoint {
            check(expectedRevision == value.revision)
            value = HealthSyncCheckpoint((++writes).toString(), state)
            return value
        }

        override suspend fun clear() {
            value = HealthSyncCheckpoint((++writes).toString(), HealthSyncState())
        }
    }

    @Test fun manualRevocationDuringSnapshotPurgesUnconfirmedData() = verifyRevocation(false)

    @Test fun manualRevocationDuringIncrementalPagePurgesUnconfirmedData() = verifyRevocation(true)

    private fun verifyRevocation(duringPage: Boolean) = runBlocking {
        val store = Store()
        var granted = setOf(category)
        var pages = 0
        val gateway =
            object : HealthGateway {
                override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, granted)

                override suspend fun changesToken(category: HealthCategory) = "token"

                override suspend fun disconnect() {
                    granted = emptySet()
                }

                override suspend fun read(
                    categories: Set<HealthCategory>,
                    window: HealthWindow,
                ): HealthReadResult {
                    if (!duringPage) granted = emptySet()
                    return HealthReadResult(listOf(item))
                }

                override suspend fun changes(
                    category: HealthCategory,
                    token: String,
                    window: HealthWindow,
                    knownSources: Set<String>,
                ): HealthChangesPage {
                    pages++
                    granted = emptySet()
                    return HealthChangesPage(listOf(HealthChange.Upsert(item)), "next", false)
                }
            }
        var commits = 0
        val importer =
            HealthImporter(
                gateway,
                { HealthJournalSnapshot(emptyList()) },
                { _, _ ->
                    commits++
                    0
                },
                HealthSynchronizer(gateway, store),
            )
        importer.read(setOf(category), HealthWindow.recent(7, now, "UTC"))
        assertTrue(importer.state.value.error)
        assertNull(importer.state.value.review)
        assertEquals(0, commits)
        assertTrue(
            "Revoked data retained, incremental=$duringPage",
            store.value.state.records.isEmpty(),
        )
        assertTrue(store.value.state.cursors.isEmpty())
        assertEquals(if (duringPage) 1 else 0, pages)
    }
}
