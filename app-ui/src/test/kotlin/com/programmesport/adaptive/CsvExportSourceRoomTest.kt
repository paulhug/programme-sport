package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real ephemeral Room/source boundary, synthetic snapshots only; no storage implementation override. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class CsvExportSourceRoomTest {
    private val clock=Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"),ZoneOffset.UTC)
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private inline fun <T> database(block:(LocalDatabase)->T):T {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        restoreOwner.attach(db)
        try {return block(db)} finally {db.close()}
    }
    @Test fun targetedConversationErasureRetiresExportButPreservesUnrelatedWorkoutUndo()=runBlocking<Unit> {
        database {db->
            val repo=Repository(db,clock)
            repo.saveActivity(Activity("SYNTHETIC-csv-undo","run",1000,"UTC",duration=60,sources=emptyList()))
            val undo=repo.deleteWorkout("SYNTHETIC-csv-undo")
            val conversation="SYNTHETIC-conversation"
            repo.commitAssistantTurn(repo.beginAssistantCommit(conversation),AssistantTurn("SYNTHETIC-csv-turn",conversation,1000,
                "SYNTHETIC private question","SYNTHETIC reply","synthetic"))
            val source=repo.captureJournalSource()
            Repository(db,clock).deleteConversation(conversation)
            assertTrue(repo.conversation(conversation).isEmpty())
            assertFalse(repo.journalSourceCurrent(source));assertTrue(repo.undoSecondsLeft(undo)>0)
            repo.undoJournalChange(undo)
            assertEquals("SYNTHETIC-csv-undo",Snapshot(repo.current(),true).activities.single().id)
        }
    }
    @Test fun realRestoreOfIdenticalHeadsRetiresExportProofAndNewProofWorks()=runBlocking<Unit> {
        database {db->
            val repo=Repository(db,clock)
            repo.saveActivity(Activity("SYNTHETIC-csv-head","run",1000,"UTC",duration=60,sources=emptyList()))
            val image=repo.backup();val source=repo.captureJournalSource()
            Repository(db,clock).restore(image)
            assertEquals(image.entries,repo.backup().entries);assertFalse(repo.journalSourceCurrent(source))
            assertTrue(repo.journalSourceCurrent(repo.captureJournalSource()))
        }
    }
    @Test fun rejectedRestoreStillRetiresExportIntentWithoutChangingJournalOrUndo()=runBlocking<Unit> {
        database {db->
            val repo=Repository(db,clock)
            repo.saveActivity(Activity("SYNTHETIC-csv-head","run",1000,"UTC",duration=60,sources=emptyList()))
            val image=repo.backup();val source=repo.captureJournalSource()
            assertTrue(runCatching {Repository(db,clock).restore(image.copy(schema=Versions.DB+1))}.isFailure)
            assertEquals(image.entries,repo.backup().entries);assertFalse(repo.journalSourceCurrent(source))
            assertTrue(repo.journalSourceCurrent(repo.captureJournalSource()))
        }
    }
    @Test fun ordinaryAppendKeepsSameSourceAndDifferentDatabaseCannotAdoptIt()=runBlocking<Unit> {
        database {db->database {other->
            val repo=Repository(db,clock);val source=repo.captureJournalSource()
            repo.saveActivity(Activity("SYNTHETIC-csv-normal","run",1000,"UTC",duration=60,sources=emptyList()))
            assertTrue(repo.journalSourceCurrent(source));assertFalse(Repository(other,clock).journalSourceCurrent(source))
        }}
    }
    @Test fun sourceIsAlreadyBlockedWhileActualPrivacyDeletionIsInsideItsSqlTransaction()=runBlocking<Unit> {
        val reached=CountDownLatch(1);val release=CountDownLatch(1);val blocked=AtomicBoolean()
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java)
            .setQueryCallback({sql,_->
                if(sql.startsWith("DELETE FROM journal_metadata",ignoreCase=true) && blocked.compareAndSet(false,true)) {
                    reached.countDown();check(release.await(10,TimeUnit.SECONDS))
                }
            },java.util.concurrent.Executor {it.run()}).build().also(restoreOwner::attach)
        try {
            val repo=Repository(db,clock);val conversation="SYNTHETIC-blocked-erasure"
            repo.commitAssistantTurn(repo.beginAssistantCommit(conversation),AssistantTurn("SYNTHETIC-blocked-turn",conversation,1000,
                "SYNTHETIC private question","SYNTHETIC reply","synthetic"))
            val before=repo.captureJournalSource()
            val deletion=async(Dispatchers.IO) {Repository(db,clock).deleteConversation(conversation)}
            var during:Any?=null
            try {
                assertTrue("Actual privacy transaction reached its first deletion",reached.await(10,TimeUnit.SECONDS))
                assertFalse(repo.journalSourceCurrent(before))
                during=repo.captureJournalSource();assertFalse(repo.journalSourceCurrent(during!!))
            } finally {release.countDown()}
            deletion.await()
            assertFalse(repo.journalSourceCurrent(during!!));assertTrue(repo.journalSourceCurrent(repo.captureJournalSource()))
            assertTrue(repo.conversation(conversation).isEmpty())
        } finally {release.countDown();db.close()}
    }

}
