package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class FunctionalConvergenceRepositoryTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val f=FunctionalConvergenceFixture
    private val pack=ContentPack.load()
    private fun test(body:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),LocalDatabase::class.java).build()
        try {val repo=Repository(db,Clock.fixed(f.instant,f.zone));f.seed(repo,pack);body(repo)}finally {db.close()}
    }
    @Test fun correctionDowngradesCompletedToPartialThenAbandonedWithoutChangingIdentity()=test {repo->
        var session=f.closed(repo,pack)
        val before=repo.activity(session.id)!!
        for ((index,step) in session.actual.map {it.step}.withIndex()) {
            val action=Action("SYNTHETIC-reset-$index",session.id,ActionKind.RESET_STEP,f.now+index,0,"SYNTHETIC",target=step)
            assertEquals(SessionCommit.APPLIED,repo.commitSession(SessionCommand(action,SessionRevision.of(session))))
            session=Snapshot(repo.current(),true).sessions.single {it.id==session.id}
            val activity=repo.activity(session.id)!!
            assertEquals(if(index==0)ActivityState.PARTIAL else ActivityState.ABANDONED,activity.state)
            assertEquals(SessionReducer.activity(session,f.zone.id).state,activity.state)
            assertEquals(before.id,activity.id);assertEquals(before.at,activity.at);assertEquals(before.sources,activity.sources)
            assertEquals(session.actual,activity.sets);assertTrue(activity.corrected)
            val heads=repo.current()
            assertEquals(SessionCommit.REPLAY,repo.commitSession(SessionCommand(action,SessionRevision.of(session))))
            assertEquals(heads,repo.current())
        }
        assertFalse(ActivityFacts.isTrainingInput(repo.activity(session.id)!!))
        assertEquals(1,Snapshot(repo.current(),true).activities.count {it.id==session.id})
    }
    @Test fun correctionInvalidatesReviewedWeekAndCannotConfirmStaleP4()=test {repo->
        val session=f.closed(repo,pack)
        val value=CapabilityUi.invoke(CapabilityRequest.AdoptWeek,Snapshot(repo.current(),true),pack,f.now)
        assertTrue(value.message,value.succeeded)
        val draft=repo.prepareAction(requireNotNull(value.value),pack=pack)
        val action=Action("SYNTHETIC-reset",session.id,ActionKind.RESET_STEP,f.now,0,"SYNTHETIC",target=session.actual.first().step)
        repo.commitSession(SessionCommand(action,SessionRevision.of(session)))
        val before=repo.current();val gateway=AssistantGateway(Clock.fixed(f.instant,f.zone))
        val error=runCatching {repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))}.exceptionOrNull()
        assertNotNull("A stale proposal must not write",error)
        assertEquals(before,repo.current())
        assertEquals(2,Snapshot(before,true).goals.size)
        assertFalse(Snapshot(before,true).input(pack).activities.any {it.id=="SYNTHETIC-abandoned"})
    }
    @Test fun outdoorReviewAndRestoreKeepTheSameFactsWithoutPromotingAnUnverifiedOuting()=test {repo->
        val before=Snapshot(repo.current(),true)
        val unverified=before.activities.single {it.id=="SYNTHETIC-outdoor"}
        assertFalse(before.input(pack).activities.any {it.id==unverified.id})
        val verified=unverified.copy(reviewState=ReviewState.VERIFIED,corrected=true)
        repo.put("activity",verified.id,Codec.json.encodeToString(verified),verified.at)
        assertEquals(1,Snapshot(repo.current(),true).input(pack).activities.count {it.id==verified.id})
        val saved=repo.backup()
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),LocalDatabase::class.java).build()
        try {
            val restored=Repository(db,Clock.fixed(f.instant,f.zone))
            val refused=runCatching { restored.restore(saved) }.exceptionOrNull()
            assertTrue(refused is IllegalArgumentException)
            assertEquals("AUTOMATIC_BACKUP_OWNER_UNAVAILABLE",refused!!.message)
            assertTrue(restored.backup().entries.isEmpty())
            restoreOwner.attach(db)
            val receipt=restored.restore(saved)
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),restored.automaticJournalBackups())
            assertEquals(saved.entries,restored.backup().entries)
            val snapshot=Snapshot(restored.current(),true)
            assertEquals(Snapshot(repo.current(),true).activities.sortedBy {it.id},snapshot.activities.sortedBy {it.id})
            assertEquals(before.tests,snapshot.tests);assertEquals(before.pain,snapshot.pain)
            assertFalse(snapshot.settings.assistantHealthAccess)
            assertEquals(1,snapshot.activities.count {it.id==verified.id})
            restored.restore(saved)
            assertEquals(2,restored.automaticJournalBackups().size)
            assertEquals(saved.entries,restored.backup().entries)
            assertEquals(snapshot.activities.sortedBy {it.id},Snapshot(restored.current(),true).activities.sortedBy {it.id})
            val a=CapabilityUi.invoke(CapabilityRequest.WeekReview,Snapshot(repo.current(),true),pack,f.now)
            val b=CapabilityUi.invoke(CapabilityRequest.WeekReview,Snapshot(restored.current(),true),pack,f.now)
            assertTrue(a.succeeded);assertTrue(b.succeeded)
            assertEquals(a.value,b.value)
        } finally {db.close()}
    }

    @Test fun editingAResultDoesNotReviveAnActivityExplicitlyCancelledInTheJournal()=test {repo->
        val session=f.closed(repo,pack)
        val cancelled=repo.activity(session.id)!!.copy(state=ActivityState.CANCELLED)
        repo.put("activity",cancelled.id,Codec.json.encodeToString(cancelled),cancelled.at)
        val old=session.actual.first()
        val revised=old.copy(reps=(old.reps ?: 5)+1)
        val action=Action("SYNTHETIC-edit-cancelled",session.id,ActionKind.EDIT_RESULT,f.now,0,"SYNTHETIC",result=revised,target=old.id)
        assertEquals(SessionCommit.APPLIED,repo.commitSession(SessionCommand(action,SessionRevision.of(session))))
        assertEquals(ActivityState.CANCELLED,repo.activity(session.id)!!.state)
        assertFalse(Snapshot(repo.current(),true).input(pack).activities.any {it.id==session.id})
        val current=Snapshot(repo.current(),true).sessions.single {it.id==session.id}
        val reset=Action("SYNTHETIC-reset-cancelled",session.id,ActionKind.RESET_STEP,f.now,0,"SYNTHETIC",target=old.step)
        repo.commitSession(SessionCommand(reset,SessionRevision.of(current)))
        assertEquals(ActivityState.CANCELLED,repo.activity(session.id)!!.state)
        assertFalse(Snapshot(repo.current(),true).input(pack).activities.any {it.id==session.id})
    }

}
