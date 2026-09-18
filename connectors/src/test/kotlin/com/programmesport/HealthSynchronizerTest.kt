package com.programmesport

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthSynchronizerTest {
    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()
    private val window = HealthWindow.recent(7, now, "UTC")
    private val category = HealthCategory.WEIGHT
    private val empty = HealthJournalSnapshot(emptyList())

    private fun weight(id: String = "a", value: Double = 80.0, at: Long = now - 60000) =
        HealthImport.observation(
            category,
            "record/$id",
            "weight",
            value,
            "kg",
            at,
            "UTC",
            "watch",
            now,
        )

    private class Store : HealthSyncStore {
        var value = HealthSyncCheckpoint("0", HealthSyncState())
        private var sequence = 0

        override suspend fun load() = value

        override suspend fun save(
            expectedRevision: String,
            state: HealthSyncState,
        ): HealthSyncCheckpoint {
            require(expectedRevision == value.revision)
            value = HealthSyncCheckpoint((++sequence).toString(), state)
            return value
        }

        override suspend fun clear() {
            value = HealthSyncCheckpoint((++sequence).toString(), HealthSyncState())
        }
    }

    private class Gateway : HealthGateway {
        var grant = HealthCategory.entries.toSet()
        var records = emptyList<IncomingHealthRecord>()
        val calls = mutableListOf<String>()
        var sequence = 0
        var handler: (String) -> HealthChangesPage = {
            HealthChangesPage(emptyList(), "$it-done", false)
        }

        override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, grant)

        override suspend fun read(
            categories: Set<HealthCategory>,
            window: HealthWindow,
        ): HealthReadResult {
            calls += "read"
            return HealthReadResult(
                records.filter {
                    it.category in categories && it.at >= window.from && it.at < window.until
                }
            )
        }

        override suspend fun changesToken(category: HealthCategory): String {
            calls += "token"
            return "start-${++sequence}"
        }

        override suspend fun changes(
            category: HealthCategory,
            token: String,
            window: HealthWindow,
            knownSources: Set<String>,
        ): HealthChangesPage {
            calls += token
            return handler(token)
        }

        override suspend fun disconnect() {
            grant = emptySet()
        }
    }

    @Test
    fun interruptedPageResumesFromDurableCursorWithUnconfirmedValues() = runBlocking {
        val store = Store()
        val gateway =
            Gateway().apply {
                records = listOf(weight())
                handler = { token ->
                    if (token == "start-1")
                        HealthChangesPage(
                            listOf(HealthChange.Upsert(weight(value = 81.0))),
                            "page-2",
                            true,
                        )
                    else throw java.io.IOException("interruption")
                }
            }
        try {
            HealthSynchronizer(gateway, store).collect(setOf(category), window, empty)
            fail()
        } catch (_: java.io.IOException) {}
        assertEquals(listOf("token", "read", "start-1", "page-2"), gateway.calls)
        assertEquals("page-2", store.value.state.cursors[category]!!.token)
        assertEquals(weight(value = 81.0), store.value.state.records.single())
        gateway.calls.clear()
        gateway.handler = { token ->
            assertEquals("page-2", token)
            HealthChangesPage(listOf(HealthChange.Upsert(weight("b"))), "done", false)
        }
        val restarted = HealthSynchronizer(gateway, store)
        val result = restarted.collect(setOf(category), window, empty).first
        assertEquals(listOf("page-2"), gateway.calls)
        assertEquals(
            setOf("record/a", "record/b"),
            result.state.records.map { it.sourceId }.toSet(),
        )
        val preview = restarted.review(result, empty)
        restarted.acknowledge(preview)
        assertTrue(store.value.state.records.isEmpty())
        assertEquals("done", store.value.state.cursors[category]!!.token)
    }

    @Test
    fun expiredTokenRereadsWithoutInferringDeletionsAndRetainsWarningAcrossRestart() = runBlocking {
        val store = Store()
        val gateway = Gateway().apply { records = listOf(weight()) }
        val sync = HealthSynchronizer(gateway, store)
        val first = sync.collect(setOf(category), window, empty).first
        sync.acknowledge(sync.review(first, empty))
        gateway.records = emptyList()
        gateway.handler = { token ->
            if (token == "start-1-done") HealthChangesPage(emptyList(), "", false, expired = true)
            else HealthChangesPage(emptyList(), "fresh", false)
        }
        val result = sync.collect(setOf(category), window, empty).first
        assertTrue(result.state.deletions.isEmpty())
        assertTrue(result.state.notice!!.contains("expiré"))
        assertEquals(2, gateway.sequence)
        assertEquals("fresh", result.state.cursors[category]!!.token)
        assertNotNull(HealthSynchronizer(gateway, store).pending(setOf(category)).state.notice)
    }

    @Test
    fun orderedDeletionReplacesPendingUpsertAndUnknownSourceDoesNotCreateFact() = runBlocking {
        val store = Store()
        val gateway =
            Gateway().apply {
                records = listOf(weight())
                handler = {
                    HealthChangesPage(
                        listOf(
                            HealthChange.Delete(HealthDeletion(category, "record/a", now)),
                            HealthChange.Delete(HealthDeletion(category, "record/unknown", now)),
                        ),
                        "done",
                        false,
                    )
                }
            }
        val sync = HealthSynchronizer(gateway, store)
        val result = sync.collect(setOf(category), window, empty).first
        assertTrue(result.state.records.isEmpty())
        assertEquals("record/a", result.state.deletions.single().sourceId)
        assertFalse(sync.review(result, empty).deletionItems.single().removable)
    }

    @Test
    fun wideningWindowDrainsOldCursorBeforeReadingAdditionalHistory() = runBlocking {
        val store = Store()
        val gateway = Gateway().apply { records = listOf(weight()) }
        val sync = HealthSynchronizer(gateway, store)
        sync.collect(setOf(category), window, empty)
        gateway.calls.clear()
        gateway.handler = { token -> HealthChangesPage(emptyList(), "$token-next", false) }
        sync.collect(setOf(category), HealthWindow.recent(28, now, "UTC"), empty)
        assertEquals(listOf("start-1-done", "read", "start-1-done-next"), gateway.calls)
        assertEquals(1, gateway.sequence)
    }

    @Test
    fun malformedContinuationCannotAdvanceCursorOrAcceptItsPage() = runBlocking {
        val store = Store()
        val gateway =
            Gateway().apply {
                records = listOf(weight())
                handler = { token ->
                    HealthChangesPage(listOf(HealthChange.Upsert(weight("b"))), token, true)
                }
            }
        try {
            HealthSynchronizer(gateway, store).collect(setOf(category), window, empty)
            fail()
        } catch (_: IllegalArgumentException) {}
        assertEquals("start-1", store.value.state.cursors[category]!!.token)
        assertEquals(listOf(weight()), store.value.state.records)
    }

    @Test
    fun oldKnownCorrectionsAreKeptAndRevocationDropsOnlyUnconfirmedScope() = runBlocking {
        val store = Store()
        val gateway = Gateway().apply { records = listOf(weight()) }
        val sync = HealthSynchronizer(gateway, store)
        sync.collect(setOf(category), window, empty)
        val old = weight(at = window.from - 86400000)
        gateway.handler = { HealthChangesPage(listOf(HealthChange.Upsert(old)), "changed", false) }
        val result =
            sync
                .collect(setOf(category), window, empty.copy(knownSourceIds = setOf("record/a")))
                .first
        assertEquals(old, result.state.records.single())
        val cleared = sync.pending(emptySet())
        assertTrue(cleared.state.cursors.isEmpty())
        assertTrue(cleared.state.records.isEmpty())
    }

    @Test
    fun reopenedImporterRestoresPreviewWithoutReadingProviderAgainAndCanAcknowledgeSkippedItems() =
        runBlocking {
            val store = Store()
            val gateway = Gateway().apply { records = listOf(weight()) }
            val sync = HealthSynchronizer(gateway, store)
            sync.collect(setOf(category), window, empty)
            gateway.calls.clear()
            var committed = 0
            val importer =
                HealthImporter(
                    gateway,
                    { empty },
                    { review, choices ->
                        assertEquals(1, review.records.size)
                        assertTrue(choices.isEmpty())
                        committed++
                        0
                    },
                    HealthSynchronizer(gateway, store),
                )
            importer.refresh()
            assertEquals(weight(), importer.state.value.review!!.records.single())
            assertTrue(gateway.calls.isEmpty())
            importer.confirm(emptyMap())
            assertEquals(1, committed)
            assertTrue(store.value.state.records.isEmpty())
            assertNull(importer.state.value.review)
        }

    @Test
    fun restoredJournalInvalidatesAnOlderAcknowledgement() = runBlocking {
        val store = Store()
        val gateway = Gateway().apply { records = listOf(weight()) }
        val sync = HealthSynchronizer(gateway, store)
        val review = sync.review(sync.collect(setOf(category), window, empty).first, empty)
        store.clear()
        try {
            sync.acknowledge(review)
            fail()
        } catch (_: IllegalArgumentException) {}
        assertTrue(store.value.state.records.isEmpty())
    }

    @Test
    fun recordArrivingAfterInitialSnapshotEndIsStagedBeforeAdvancingTheCursor() = runBlocking {
        val store = Store()
        val arrived = weight(at = window.until + 1000)
        val gateway =
            Gateway().apply {
                handler = { HealthChangesPage(listOf(HealthChange.Upsert(arrived)), "done", false) }
            }
        val result =
            HealthSynchronizer(gateway, store).collect(setOf(category), window, empty).first
        assertEquals(arrived, result.state.records.single())
        assertEquals("done", result.state.cursors[category]!!.token)
    }
}
