package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.nio.ByteBuffer
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** File-backed Framework SQLite/repository reopen. Not SQLCipher JNI or OS process death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36], application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class RepositoryRestoreSafetyTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun open(name:String)=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
    /** Keep the complete unique UUID, with room for SQLite's sidecar names in a Windows Robolectric sandbox. */
    private fun databaseName(): String {
        val id = UUID.randomUUID()
        val bytes = ByteBuffer.allocate(16).putLong(id.mostSignificantBits).putLong(id.leastSignificantBits).array()
        return "r" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + ".db"
    }
    private fun payload(id:String, label:String="SYNTHETIC original")=Codec.json.encodeToString(
        Activity(id,"walk",1000,"UTC",duration=60,sources=listOf(Source(Origin.MANUAL,label,at=1000))))

    private suspend fun seedConversation(db:LocalDatabase,count:Int) {
        db.withTransaction {
            repeat(count) {i ->
                val id="turn-${i.toString().padStart(4,'0')}"
                val turn=AssistantTurn(id,"SYNTHETIC erased thread",i.toLong()+1,"SYNTHETIC question","SYNTHETIC answer","fixture")
                val text=Codec.json.encodeToString(turn)
                db.events().insert(EventRow(id,id,"assistant_turn",turn.at,turn.at,"UTC",text,null,false))
                db.events().metadata(JournalMetadata.from(id,"assistant_turn",text)!!)
                db.events().head(Head("assistant_turn:$id",id))
            }
        }
    }

    @Test fun erasureRemovesMoreThanTwoThousandTurnsIncludingOldAndDeletedVersions()=runBlocking {
        val name=databaseName();var db=open(name)
        try {
            seedConversation(db,2003);val repo=Repository(db)
            repo.delete("assistant_turn","turn-0000")
            repo.put("activity","keep",payload("keep"),1000)
            repo.setConversationMeta("SYNTHETIC erased thread",ConversationMeta(title="SYNTHETIC title"))
            repo.deleteConversation("SYNTHETIC erased thread")
            db.close();db=open(name)
            val remaining=Repository(db).backup().entries
            assertEquals(listOf("activity"),remaining.map {it.kind})
            assertEquals("keep",remaining.single().entity)
        } finally {db.close();context.deleteDatabase(name)}
    }

    @Test fun failureAfterOnePurgedPageRollsBackEveryDeletionAfterReopen()=runBlocking {
        val name=databaseName();var db=open(name)
        try {
            seedConversation(db,201);val repo=Repository(db);val before=repo.backup()
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_purge_abort BEFORE DELETE ON journal WHEN OLD.entity='turn-0150' BEGIN SELECT RAISE(ABORT,'SYNTHETIC_PURGE_ABORT'); END")
            assertThrows(Exception::class.java) {runBlocking {repo.deleteConversation("SYNTHETIC erased thread")}}
            db.close();db=open(name)
            assertEquals(before.entries,Repository(db).backup().entries)
            assertEquals(201,Repository(db).conversationTurnCount("SYNTHETIC erased thread"))
        } finally {db.close();context.deleteDatabase(name)}
    }

    @Test fun oldSnapshotCannotResurrectLocalDeletionAndFailureSurvivesReopen()=runBlocking {
        val name=databaseName(); var db=open(name)
        try {
            restoreOwner.attach(db)
            val repo=Repository(db);repo.put("activity","a",payload("a"),1000)
            val old=repo.backup();repo.delete("activity","a");val deleted=repo.backup()
            assertThrows(IllegalArgumentException::class.java) {runBlocking {repo.restore(old)}}
            assertEquals(deleted.entries,repo.backup().entries)
            assertThrows(IllegalArgumentException::class.java) {runBlocking {repo.restore(old.copy(entries=emptyList()))}}
            assertEquals(deleted.entries,repo.backup().entries)
            assertTrue(repo.automaticJournalBackups().isEmpty())
            val first=repo.restore(deleted);val second=repo.restore(deleted)
            restoreOwner.assertPrivateArchive(db,first.automaticBackup)
            restoreOwner.assertPrivateArchive(db,second.automaticBackup)
            assertEquals(listOf(deleted.entries.size,deleted.entries.size),repo.automaticJournalBackups().map {it.entryCount})
            db.close();db=open(name);val reopened=Repository(db)
            assertEquals(deleted.entries,reopened.backup().entries)
            assertTrue(Journal.visible(reopened.backup().entries).isEmpty())
        } finally {db.close();context.deleteDatabase(name)}
    }

    @Test fun collidingImmutableIdOrMalformedSnapshotNeverPartiallyReplacesJournal()=runBlocking {
        val name=databaseName();var db=open(name)
        try {
            val repo=Repository(db);repo.put("activity","a",payload("a"),1000);val before=repo.backup()
            val collided=before.copy(entries=before.entries.map {it.copy(payload=payload("a","SYNTHETIC changed"))})
            assertTrue(Journal.validate(collided.entries).isEmpty())
            assertThrows(IllegalArgumentException::class.java) {runBlocking {repo.restore(collided)}}
            for (bad in listOf(before.copy(schema=Versions.DB+1),before.copy(entries=before.entries+before.entries),
                before.copy(entries=before.entries.map {it.copy(recorded=Long.MAX_VALUE)}))) {
                assertThrows(IllegalArgumentException::class.java) {runBlocking {repo.restore(bad)}}
            }
            db.close();db=open(name)
            assertEquals(before.entries,Repository(db).backup().entries)
        } finally {db.close();context.deleteDatabase(name)}
    }
}
