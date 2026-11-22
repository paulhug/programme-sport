package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.nio.ByteBuffer
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** File-backed transactions and reopen using Framework SQLite, not SQLCipher JNI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class RestoreSafetyAuditTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build().also(restoreOwner::attach)
    /** Keep the complete unique UUID, with room for SQLite's sidecar names in a Windows Robolectric sandbox. */
    private fun databaseName(): String {
        val id = UUID.randomUUID()
        val bytes = ByteBuffer.allocate(16).putLong(id.mostSignificantBits).putLong(id.leastSignificantBits).array()
        return "a" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + ".db"
    }
    private fun count(db: LocalDatabase, sql: String): Long =
        db.openHelper.readableDatabase.query(sql).use { cursor -> cursor.moveToFirst(); cursor.getLong(0) }
    private val clock = Clock.fixed(Instant.ofEpochMilli(2000), ZoneOffset.UTC)
    private fun fact() = Observation("SYNTHETIC-fact", "weight", 72.0, "kg", 1000, "UTC", Source(Origin.MANUAL, "SYNTHETIC", at = 1000))

    @Test fun conversationEraseCoversMoreThan2000TurnsAndEveryRevisionAtomically() = runBlocking {
        val name = databaseName()
        var db = open(name)
        try {
            val turns = (0..2000).map { i ->
                val turn = AssistantTurn("SYNTHETIC-$i", "SYNTHETIC-delete", 1000, "SYNTHETIC input", "SYNTHETIC answer", "fixture")
                Entry("SYNTHETIC-event-$i", turn.id, "assistant_turn", 1000, 1000, "UTC", Codec.json.encodeToString(turn), null, false)
            }
            val other = AssistantTurn("SYNTHETIC-kept", "SYNTHETIC-other", 1000, "SYNTHETIC other", "SYNTHETIC preserved", "fixture")
            val kept = Entry("SYNTHETIC-event-kept", other.id, "assistant_turn", 1000, 1000, "UTC", Codec.json.encodeToString(other), null, false)
            val revision = turns.first().copy(id = "SYNTHETIC-revision", recorded = 1001, supersedes = turns.first().id)
            val repo = Repository(db, clock)
            val receipt=repo.restore(Backup(Versions.DB, 2000, turns + kept + revision))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),repo.automaticJournalBackups())
            assertEquals(2002L, count(db, "SELECT COUNT(*) FROM journal_search WHERE journal_search MATCH 'input'"))
            repo.deleteConversation("SYNTHETIC-delete")
            assertEquals(listOf(kept), repo.backup().entries)
            assertEquals(0L, count(db, "SELECT COUNT(*) FROM journal_search WHERE journal_search MATCH 'input'"))
            assertEquals(0L, count(db, "SELECT COUNT(*) FROM journal_metadata WHERE conversation='SYNTHETIC-delete'"))
            db.close(); db = open(name)
            val fresh = Repository(db, clock)
            assertEquals(listOf(kept), fresh.backup().entries)
            assertEquals(0L, count(db, "SELECT COUNT(*) FROM journal_search WHERE journal_search MATCH 'input'"))
            assertTrue(fresh.conversation("SYNTHETIC-delete").isEmpty())
            assertEquals(listOf(other), fresh.conversation("SYNTHETIC-other"))
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun staleSnapshotCannotResurrectDeletedDataOrDiscardItsDeletionAfterReopen() = runBlocking {
        val name = databaseName()
        var db = open(name)
        try {
            var repo = Repository(db, clock)
            val value = fact()
            repo.put("observation", value.id, Codec.json.encodeToString(value), value.at)
            val stale = repo.backup()
            repo.delete("observation", value.id)
            val deleted = repo.backup()
            assertTrue(deleted.entries.last().deleted)
            for (incoming in listOf(stale, stale.copy(entries = emptyList()))) {
                try { repo.restore(incoming); fail("Deleted fact must not return") }
                catch (expected: IllegalArgumentException) { assertTrue(expected.message!!.startsWith("RESTORE_")) }
                assertEquals(deleted.entries, repo.backup().entries)
            }
            db.close(); db = open(name); repo = Repository(db, clock)
            assertEquals(deleted.entries, repo.backup().entries)
            assertTrue(repo.current().none { it.kind == "observation" })
            assertTrue(repo.automaticJournalBackups().isEmpty())
            val first=repo.restore(deleted);val second=repo.restore(deleted)
            restoreOwner.assertPrivateArchive(db,first.automaticBackup)
            restoreOwner.assertPrivateArchive(db,second.automaticBackup)
            assertEquals(listOf(deleted.entries.size,deleted.entries.size),repo.automaticJournalBackups().map {it.entryCount})
            assertEquals(deleted.entries, repo.backup().entries)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun immutableEventIdCollisionRejectsWholeRestoreBeforeAnyWrite() = runBlocking {
        val name = databaseName()
        val db = open(name)
        try {
            val repo = Repository(db, clock); val value = fact()
            repo.put("observation", value.id, Codec.json.encodeToString(value), value.at)
            val before = repo.backup()
            val collision = before.copy(entries = before.entries.map {
                it.copy(payload = Codec.json.encodeToString(value.copy(value = 99.0)))
            })
            assertTrue(Journal.validate(collision.entries).isEmpty())
            try { repo.restore(collision); fail("Collision accepted") }
            catch (expected: IllegalArgumentException) { assertEquals("RESTORE_EVENT_ID_CONFLICT", expected.message) }
            assertEquals(before.entries, repo.backup().entries)
            assertTrue(repo.automaticJournalBackups().isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
