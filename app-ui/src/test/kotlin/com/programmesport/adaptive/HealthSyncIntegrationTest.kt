package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class HealthSyncIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val category = HealthCategory.WEIGHT

    private fun record() =
        HealthImport.observation(
            category,
            "record/w",
            "weight",
            80.0,
            "kg",
            now - 60000,
            "UTC",
            "watch",
            now,
        )

    private fun database() =
        Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext<Context>(),
                LocalDatabase::class.java,
            )
            .build().also(restoreOwner::attach)

    private fun cipher(): HealthSyncCipher {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return HealthSyncCipher { key }
    }

    private suspend fun initial(repo: Repository) {
        val preview = HealthImport.review(listOf(record()), repo.healthSnapshot())
        repo.importHealth(preview, HealthImport.defaults(preview))
    }

    private suspend fun deleted(repo: Repository) =
        HealthImport.review(
            emptyList(),
            repo.healthSnapshot(),
            listOf(HealthDeletion(category, record().sourceId, now)),
        )

    @Test
    fun encryptedCheckpointSurvivesReopenAndIsExcludedFromBackupAndInvalidatedByRestore() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "health-checkpoint.db"
            context.deleteDatabase(name)
            val cipher = cipher()
            var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            try {
                var repo = Repository(db, clock)
                var store = EncryptedHealthSyncStore(repo, cipher)
                val blank = store.load()
                val state =
                    HealthSyncState(
                        cursors =
                            mapOf(category to HealthCursor("private-cursor", now - 100000, "UTC")),
                        records = listOf(record()),
                        selected = setOf(category),
                        window = HealthWindow.recent(7, now, "UTC"),
                    )
                val saved = store.save(blank.revision, state)
                val row = repo.healthCheckpoint()
                assertFalse(row.encrypted!!.contains("private-cursor"))
                assertFalse(row.encrypted!!.contains("record/w"))
                val backup = repo.backup()
                assertTrue(backup.entries.isEmpty())
                assertFalse(Codec.json.encodeToString(backup).contains("private-cursor"))
                db.close()
                db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
                repo = Repository(db, clock)
                store = EncryptedHealthSyncStore(repo, cipher)
                assertEquals(saved, store.load())
                val preview =
                    HealthImport.review(state.records, repo.healthSnapshot())
                        .copy(checkpointRevision = saved.revision)
                restoreOwner.attach(db)
                val restoreReceipt=repo.restore(backup)
                assertAuthenticatedRestore(repo,restoreReceipt,backup.entries,emptyList())
                assertEquals(HealthSyncState(), store.load().state)
                try {
                    store.save(saved.revision, state)
                    fail("Stale checkpoint restored")
                } catch (_: IllegalArgumentException) {}
                try {
                    repo.importHealth(preview, HealthImport.defaults(preview))
                    fail("Stale preview imported after restore")
                } catch (_: IllegalArgumentException) {}
                assertTrue(repo.current().isEmpty())
            } finally {
                db.close()
                context.deleteDatabase(name)
            }
        }

    @Test
    fun authenticatedEncryptionRejectsTamperingAndUsesFreshNonces() {
        val cipher = cipher()
        val one = cipher.encrypt("private-cursor")
        val two = cipher.encrypt("private-cursor")
        assertNotEquals(one, two)
        assertEquals("private-cursor", cipher.decrypt(one))
        val bytes = java.util.Base64.getDecoder().decode(one)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        try {
            cipher.decrypt(java.util.Base64.getEncoder().encodeToString(bytes))
            fail("Modified ciphertext accepted")
        } catch (_: javax.crypto.AEADBadTagException) {}
    }

    @Test
    fun sourceDeletionRequiresSelectionAndCreatesAnAuditedTombstoneWithoutReplay() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            initial(repo)
            val preview = deleted(repo)
            val item = preview.deletionItems.single()
            assertTrue(item.removable)
            assertEquals(0, HealthImport.defaults(preview).size)
            assertEquals(
                1,
                repo.importHealth(
                    preview,
                    mapOf(item.entity to HealthImportChoice(HealthImportAction.REMOVE_SOURCE_COPY)),
                ),
            )
            assertTrue(repo.current().none { it.kind == "observation" })
            val receipt =
                Codec.json.decodeFromString<HealthDeletionReceipt>(repo.current().single().payload)
            assertTrue(receipt.removedCopy)
            val backup = Journal.inspect(Codec.json.encodeToString(repo.backup()))
            repo.reset()
            repo.restore(backup)
            val replay = deleted(repo)
            assertTrue(replay.deletionItems.single().acknowledged)
            assertEquals(0, repo.importHealth(replay, emptyMap()))
            assertEquals(backup, repo.backup())
            assertEquals(
                HealthImportStatus.DELETED,
                HealthImport.review(listOf(record()), repo.healthSnapshot()).items.single().status,
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun sourceDeletionCannotEraseALocalCorrectionAndIgnoredDeletionIsTraceable() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            initial(repo)
            val local =
                Codec.json.decodeFromString<Observation>(record().payload).copy(value = 79.0)
            repo.put("observation", local.id, Codec.json.encodeToString(local))
            val preview = deleted(repo)
            val item = preview.deletionItems.single()
            assertFalse(item.removable)
            val before = repo.backup()
            try {
                repo.importHealth(
                    preview,
                    mapOf(item.entity to HealthImportChoice(HealthImportAction.REMOVE_SOURCE_COPY)),
                )
                fail()
            } catch (_: IllegalArgumentException) {}
            assertEquals(before, repo.backup())
            repo.importHealth(preview, emptyMap())
            assertEquals(
                local,
                Codec.json.decodeFromString<Observation>(
                    repo.current().single { it.kind == "observation" }.payload
                ),
            )
            val receipt =
                Codec.json.decodeFromString<HealthDeletionReceipt>(
                    repo.current().single { it.kind == "health_deletion" }.payload
                )
            assertFalse(receipt.removedCopy)
            assertEquals(listOf(local.id), receipt.relatedEntities)
            assertTrue(repo.healthSnapshot().knownSourceIds.contains("record/w"))
        } finally {
            db.close()
        }
    }

    @Test
    fun linkedManualActivityRemainsIntactWhenTheExternalSessionDisappears() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val raw =
                HealthImport.activity(
                    "record/run",
                    "run",
                    now - 60000,
                    "UTC",
                    1200,
                    "watch",
                    now,
                    "elapsed",
                )
            val local =
                Activity(
                    "manual",
                    "run",
                    now - 60000,
                    "UTC",
                    duration = 1200,
                    rpe = 4.0,
                    sources = listOf(Source(Origin.MANUAL, "Moi", at = now)),
                )
            repo.put("activity", local.id, Codec.json.encodeToString(local))
            val link = HealthImport.review(listOf(raw), repo.healthSnapshot())
            repo.importHealth(
                link,
                mapOf(raw.entity to HealthImportChoice(HealthImportAction.LINK, local.id)),
            )
            val before = repo.current().single {it.kind=="activity"}
            val preview =
                HealthImport.review(
                    emptyList(),
                    repo.healthSnapshot(),
                    listOf(HealthDeletion(HealthCategory.EXERCISE, raw.sourceId, now)),
                )
            assertFalse(preview.deletionItems.single().removable)
            repo.importHealth(preview, emptyMap())
            assertEquals(before, repo.current().single { it.kind == "activity" })
        } finally {
            db.close()
        }
    }

    @Test
    fun commitBeforeAcknowledgementReplaysAsAlreadyPresentThenCanClearTheQueue() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val store = EncryptedHealthSyncStore(repo, cipher())
            val state = HealthSyncState(records = listOf(record()), selected = setOf(category))
            val saved = store.save(store.load().revision, state)
            val first =
                HealthImport.review(state.records, repo.healthSnapshot())
                    .copy(checkpointRevision = saved.revision)
            repo.importHealth(first, HealthImport.defaults(first))
            // Simulate process death before the separate queue acknowledgement.
            val restarted = store.load()
            val replay =
                HealthImport.review(restarted.state.records, repo.healthSnapshot())
                    .copy(checkpointRevision = restarted.revision)
            assertEquals(HealthImportStatus.UNCHANGED, replay.items.single().status)
            assertEquals(0, repo.importHealth(replay, HealthImport.defaults(replay)))
            store.save(restarted.revision, state.copy(records = emptyList()))
            assertEquals(1, repo.current().size)
            assertEquals(1, repo.backup().entries.size)
        } finally {
            db.close()
        }
    }
}
