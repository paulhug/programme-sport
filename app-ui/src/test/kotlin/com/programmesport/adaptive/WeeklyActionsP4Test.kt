package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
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
class WeeklyActionsP4Test {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-10-28T09:00:00Z").toEpochMilli()
    private val zone=ZoneId.of("Europe/Paris")
    private val settings=Settings(theme="dark",easyPace=390,coachMaxMinutes=45,windows=listOf("15:00","23:00"),timeZoneId=zone.id,
        weeklyMinutes=(1..7).associateWith {45},assistantHealthAccess=false)
    private fun test(body:suspend (Repository,LocalDatabase)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),zone))
            repo.put("settings","preferences",Codec.json.encodeToString(settings),now)
            repo.put("goal","run",Codec.json.encodeToString(Goal("run","SYNTHETIC course","run","run_5k_seconds",null,"s",1.0,now+60L*86_400_000,GoalStatus.ACTIVE,now,now)),now)
            pack.equipment.forEach {repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),now)}
            body(repo,db)
        } finally {db.close()}
    }
    private suspend fun value(repo:Repository,request:CapabilityRequest):CapabilityValue {
        val result=CapabilityUi.invoke(request,Snapshot(repo.current(),true),pack,now)
        assertTrue(result.message,result.succeeded)
        return requireNotNull(result.value)
    }
    private suspend fun draft(repo:Repository,request:CapabilityRequest)=repo.prepareAction(value(repo,request),pack=pack)
    private suspend fun confirm(repo:Repository,draft:ActionDraft):ActionReceipt {
        val gateway=AssistantGateway(Clock.fixed(Instant.ofEpochMilli(now),zone))
        return repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
    }
    private suspend fun refused(block:suspend ()->Unit) {
        try {block();fail("WRITE_SHOULD_BE_REFUSED")}catch(_:IllegalArgumentException) {}
    }
    @Test fun weekUsesRealPlannerSlotsRequiresPermitRereadsAndUndoesWithoutPerformedFacts()=test {repo,_->
        val before=repo.current()
        val uiValue=value(repo,CapabilityRequest.AdoptWeek) as CapabilityValue.WeekPlan
        val ui=repo.prepareAction(uiValue,pack=pack)
        val ai=CapabilitySelection.deterministic("Prépare ma semaine proposée",assistantWorld(Snapshot(before,true),pack,now,zone),emptyList())!!
        assertTrue(ai.succeeded)
        assertEquals(uiValue.proposal.activities,(ai.value as CapabilityValue.WeekPlan).proposal.activities)
        assertEquals(before,repo.current())
        refused {repo.confirmAction(ui,AssistantGateway(),null)}
        val receipt=confirm(repo,ui)
        val after=Snapshot(repo.current(),true)
        assertEquals(uiValue.proposal.activities.sortedBy {it.id},after.activities.sortedBy {it.id})
        assertTrue(after.activities.all {it.state==ActivityState.PLANNED && it.sets.isEmpty() && it.targets.isNotEmpty()})
        assertTrue(after.sessions.isEmpty())
        assertFalse(after.settings.assistantHealthAccess)
        refused {confirm(repo,ui)}
        repo.undoJournalChange(receipt.undo)
        assertEquals(before.map {it.kind to it.payload}.sortedBy {it.first},repo.current().map {it.kind to it.payload}.sortedBy {it.first})
        assertTrue(Snapshot(repo.current(),true).activities.isEmpty())
    }
    @Test fun budgetUiAndCopilotKeepOtherPreferencesAndCanonicalUndo()=test {repo,_->
        val chosen=mapOf(1 to 30,3 to 60)
        val request=CapabilityRequest.ReplaceWeeklyBudget(chosen)
        val before=repo.current()
        val ai=CapabilitySelection.deterministic("Prépare mes disponibilités : 1=30,3=60",assistantWorld(Snapshot(before,true),pack,now,zone),emptyList())!!
        val ui=draft(repo,request)
        assertEquals(chosen,(ai.value as CapabilityValue.WeeklyBudget).minutes)
        assertTrue(ui.changes(zone).any { it.afterFr=="60 min" })
        assertEquals(before,repo.current())
        val receipt=confirm(repo,ui)
        assertEquals(settings.copy(weeklyMinutes=chosen),Snapshot(repo.current(),true).settings)
        repo.undoJournalChange(receipt.undo)
        assertEquals(settings,Snapshot(repo.current(),true).settings)
    }
    @Test fun lateCorrectionAndConsentRevocationRefuseWeekWithoutAnyPartialWrite()=test {repo,_->
        val prepared=draft(repo,CapabilityRequest.AdoptWeek)
        repo.put("settings","preferences",Codec.json.encodeToString(settings.copy(theme="light")),now)
        val before=repo.current()
        refused {confirm(repo,prepared)}
        assertEquals(before,repo.current())
        val budget=draft(repo,CapabilityRequest.ReplaceWeeklyBudget(mapOf(1 to 60)))
        repo.put("settings","preferences",Codec.json.encodeToString(settings.copy(assistantHealthAccess=true)),now)
        val changed=repo.current();refused {confirm(repo,budget)};assertEquals(changed,repo.current())
    }
    @Test fun secondPlannedInsertFailureRollsBackTheWholeWeekAndConsumesPermit()=test {repo,db->
        repo.put("goal","run-second",Codec.json.encodeToString(Goal("run-second","SYNTHETIC seconde course","run","run_10k_seconds",null,"s",1.0,now+90L*86_400_000,GoalStatus.ACTIVE,now,now)),now)
        val proposed=value(repo,CapabilityRequest.AdoptWeek) as CapabilityValue.WeekPlan
        val prepared=repo.prepareAction(proposed,pack=pack)
        assertTrue("fixture needs multiple real planner slots",proposed.proposal.activities.size>=2)
        val before=repo.current()
        val second=proposed.proposal.activities[1].id
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_week BEFORE INSERT ON journal WHEN NEW.entity='$second' BEGIN SELECT RAISE(ABORT,'SYNTHETIC'); END")
        val gateway=AssistantGateway();val permit=gateway.approveReviewed(prepared.request,false)
        var failed=false
        try {repo.confirmAction(prepared,gateway,permit)}catch(_:Exception) {failed=true}
        assertTrue(failed);assertEquals(before,repo.current())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_week")
        refused {repo.confirmAction(prepared,gateway,permit)}
        assertEquals(before,repo.current())
    }
    @Test fun anEditedAdoptedActivityPreventsUndoAndAnOldBudgetDraftCannotSurviveAba()=test {repo,_->
        val receipt=confirm(repo,draft(repo,CapabilityRequest.AdoptWeek))
        val activity=Snapshot(repo.current(),true).activities.first()
        repo.saveActivity(activity.copy(duration=activity.duration!!+60))
        val before=repo.current();refused {repo.undoJournalChange(receipt.undo)};assertEquals(before,repo.current())
        val budget=draft(repo,CapabilityRequest.ReplaceWeeklyBudget(mapOf(1 to 60)))
        repo.put("settings","preferences",Codec.json.encodeToString(settings.copy(theme="light")),now)
        repo.put("settings","preferences",Codec.json.encodeToString(settings),now)
        val changed=repo.current();refused {confirm(repo,budget)};assertEquals(changed,repo.current())
    }
    @Test fun adoptedPrescriptionStartsAndFinishesUnderTheSameIdentityAndCannotOverwriteItsRecap()=test {repo,_->
        confirm(repo,draft(repo,CapabilityRequest.AdoptWeek))
        val planned=Snapshot(repo.current(),true).activities.single()
        val plan=WeekActions.adoptedPlan(planned)
        val session=SessionReducer.start(planned.id,plan,now)
        val decision=Decision("SYNTHETIC-start",now,plan.id,plan.reasons)
        repo.start(session,decision,repo.current().map {it.id}.toSet(),planned)
        assertEquals(planned.id,repo.activeSession()!!.id)
        assertEquals(planned.targets,repo.activeSession()!!.plan.steps)
        assertEquals(SessionCommit.APPLIED,repo.act(Action("SYNTHETIC-abort",session.id,ActionKind.ABORT,now+1000,1000,"SYNTHETIC-boot")))
        val finished=Snapshot(repo.current(),true)
        assertNull(finished.live)
        assertEquals(1,finished.activities.size)
        assertEquals(planned.id,finished.activities.single().id)
        assertEquals(ActivityState.ABANDONED,finished.activities.single().state)
        assertEquals(planned.zone,finished.activities.single().zone)
        assertTrue(finished.activities.single().sources.containsAll(planned.sources))
        assertTrue(finished.sessions.single().actual.isEmpty())
        val before=repo.current()
        refused {repo.start(session,decision,expectedPlannedActivity=planned)}
        assertEquals(before,repo.current())
    }
    @Test fun correctedPlannedActivityCannotBeStartedFromAnOldPreview()=test {repo,_->
        confirm(repo,draft(repo,CapabilityRequest.AdoptWeek))
        val planned=Snapshot(repo.current(),true).activities.single()
        val plan=WeekActions.adoptedPlan(planned)
        repo.saveActivity(planned.copy(at=planned.at+60_000))
        val before=repo.current()
        refused {repo.start(SessionReducer.start(planned.id,plan,now),Decision("SYNTHETIC-stale",now,plan.id,plan.reasons),expectedPlannedActivity=planned)}
        assertEquals(before,repo.current())
    }
}
