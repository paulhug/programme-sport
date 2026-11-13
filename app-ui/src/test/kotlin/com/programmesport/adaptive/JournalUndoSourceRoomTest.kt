package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Ephemeral Room + real synthetic backup/restore path. No DAO head cloning. SDK CI only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class JournalUndoSourceRoomTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private class Time(var now:Long=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()):Clock() {
        override fun getZone()=ZoneId.of("UTC")
        override fun withZone(zone:ZoneId):Clock=this
        override fun instant()=Instant.ofEpochMilli(now)
    }
    private fun open()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java)
        .build().also(restoreOwner::attach)
    private inline fun <T> withDatabase(block:(LocalDatabase)->T):T {
        val db=open()
        try {return block(db)} finally {db.close()}
    }
    private fun activity(id:String="SYNTHETIC-undo-source")=Activity(id,"run",
        Instant.parse("2026-11-12T10:00:00Z").toEpochMilli(),"UTC",duration=600,sources=emptyList())

    @Test fun actualReplacementWithIdenticalHeadsRetiresReceiptWithinEightSeconds()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id);val image=repo.backup()
            assertEquals(8,repo.undoSecondsLeft(undo))
            Repository(db,time).restore(image)
            assertEquals(image.entries,repo.backup().entries) // restored IDs/heads are exact, not regenerated
            assertEquals(0,repo.undoSecondsLeft(undo))
            assertTrue(runCatching {repo.undoJournalChange(undo)}.isFailure)
            assertTrue(Snapshot(repo.current(),true).activities.isEmpty())
        }
    }

    @Test fun resetThenActualRestoreCannotReviveOldReceiptAndNewReceiptStillWorks()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val old=repo.deleteWorkout(activity().id);val image=repo.backup()
            val alias=Repository(db,time);alias.reset();alias.restore(image)
            assertEquals(image.entries,repo.backup().entries)
            assertTrue(runCatching {repo.undoJournalChange(old)}.isFailure)
            repo.saveActivity(activity("SYNTHETIC-fresh"))
            val fresh=repo.deleteWorkout("SYNTHETIC-fresh")
            assertEquals(8,repo.undoSecondsLeft(fresh));repo.undoJournalChange(fresh)
            assertEquals("SYNTHETIC-fresh",Snapshot(repo.current(),true).activities.single().id)
        }
    }

    @Test fun anotherDatabaseWithExactlyTheSameJournalCannotUseForeignReceipt()=runBlocking<Unit> {
        withDatabase {source->withDatabase {target->
            val time=Time();val original=Repository(source,time);original.saveActivity(activity())
            val undo=original.deleteWorkout(activity().id);val image=original.backup()
            val foreign=Repository(target,time);foreign.restore(image)
            assertEquals(image.entries,foreign.backup().entries)
            assertEquals(0,foreign.undoSecondsLeft(undo));assertTrue(runCatching {foreign.undoJournalChange(undo)}.isFailure)
            original.undoJournalChange(undo)
            assertEquals(activity().id,Snapshot(original.current(),true).activities.single().id)
            assertTrue(Snapshot(foreign.current(),true).activities.isEmpty())
        }}
    }

    @Test fun independentRepositoryOnSameLiveDatabaseCanUndoOnceWithoutChangingDeadline()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id);val alias=Repository(db,time)
            time.now+=1000;assertEquals(7,alias.undoSecondsLeft(undo));alias.undoJournalChange(undo)
            assertEquals(0,repo.undoSecondsLeft(undo));assertTrue(runCatching {repo.undoJournalChange(undo)}.isFailure)
            assertEquals(activity().id,Snapshot(repo.current(),true).activities.single().id)
        }
    }

    @Test fun deletingOneOrdinaryConversationDoesNotRetireUnrelatedWorkoutUndo()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id)
            repo.deleteConversation("SYNTHETIC-ordinary-conversation")
            assertEquals(8,repo.undoSecondsLeft(undo));repo.undoJournalChange(undo)
            assertEquals(activity().id,Snapshot(repo.current(),true).activities.single().id)
        }
    }

    @Test fun categoryPurgeRetiresEarlierReceiptEvenWhenItsWorkoutHeadWasUntouched()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id)
            val before=repo.backup().entries.filter {it.kind=="activity"}
            Repository(db,time).deleteCategory("conversations")
            assertEquals(before,repo.backup().entries.filter {it.kind=="activity"})
            assertEquals(0,repo.undoSecondsLeft(undo));assertTrue(runCatching {repo.undoJournalChange(undo)}.isFailure)
        }
    }

    @Test fun rejectedReplacementDoesNotInvalidateLiveUndo()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id);val image=repo.backup()
            assertTrue(runCatching {Repository(db,time).restore(image.copy(schema=Versions.DB+1))}.isFailure)
            assertEquals(8,repo.undoSecondsLeft(undo));repo.undoJournalChange(undo)
            assertEquals(activity().id,Snapshot(repo.current(),true).activities.single().id)
        }
    }

    @Test fun expiredReceiptNeverGetsANewWindowAfterOrdinaryWrites()=runBlocking<Unit> {
        withDatabase {db->
            val time=Time();val repo=Repository(db,time);repo.saveActivity(activity())
            val undo=repo.deleteWorkout(activity().id)
            time.now+=8001;repo.saveActivity(activity("SYNTHETIC-other"))
            assertEquals(0,repo.undoSecondsLeft(undo));assertTrue(runCatching {repo.undoJournalChange(undo)}.isFailure)
            assertEquals("SYNTHETIC-other",Snapshot(repo.current(),true).activities.single().id)
        }
    }
}
