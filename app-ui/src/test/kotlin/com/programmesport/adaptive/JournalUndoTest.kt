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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class JournalUndoTest {
    private class Time(var now: Long=10_000) : Clock() {
        override fun getZone()=ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock=this
        override fun instant()=Instant.ofEpochMilli(now)
    }
    @Test fun deletionCanBeUndoneOnceAndExpiredReceiptCannotResurrectSession() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val time=Time();val repo=Repository(db,time)
            val activity=Activity("undo-session","running",1000,"UTC",duration=600,sources=emptyList())
            repo.saveActivity(activity)
            val recorded=Snapshot(repo.current(),true).activities.single()
            val receipt=repo.deleteWorkout(activity.id)
            assertTrue(Snapshot(repo.current(),true).activities.isEmpty())
            assertTrue(runCatching {repo.saveActivity(activity)}.isFailure)
            repo.undoJournalChange(receipt)
            assertEquals(recorded,Snapshot(repo.current(),true).activities.single())
            assertTrue(runCatching {repo.undoJournalChange(receipt)}.isFailure)
            val expired=repo.deleteWorkout(activity.id)
            time.now+=8_001
            assertTrue(runCatching {repo.undoJournalChange(expired)}.isFailure)
            assertTrue(Snapshot(repo.current(),true).activities.isEmpty())
        } finally {db.close()}
    }
    @Test fun archiveUndoRefusesNewerStatusAndProgramDeletionRestoresMembershipAtomically() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Time())
            val program=GoalProgram("undo-program","Programme",created=1,modified=1)
            val goal=Goal("undo-goal","Objectif",null,"reps",10.0,"reps",1.0,null,GoalStatus.ACTIVE,1,1,programId=program.id)
            repo.saveGoalProgram(program,listOf(goal))
            val archive=repo.setGoalProgramStatus(program.id,GoalProgramStatus.ARCHIVED)
            repo.setGoalProgramStatus(program.id,GoalProgramStatus.ACTIVE)
            assertTrue(runCatching {repo.undoJournalChange(archive)}.isFailure)
            val deletion=repo.deleteGoalProgram(program.id)
            assertNull(Snapshot(repo.current(),true).goals.single().programId)
            repo.undoJournalChange(deletion)
            assertEquals(program.id,Snapshot(repo.current(),true).goals.single().programId)
            assertEquals(program.id,Snapshot(repo.current(),true).goalPrograms.single().id)
        } finally {db.close()}
    }
}
