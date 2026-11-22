package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class CoachCycleIntegrationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private fun database()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build().also(restoreOwner::attach)
    @Test fun InvalidOrDuplicateDraftBatchesRollbackAndRevisionsSurviveRestore()=runBlocking {
        val db=database();val repo=Repository(db)
        try {
            val now=System.currentTimeMillis();val gs=GoalDrafts.parse(ContentPack.load(),"15 tractions ; 70 pompes en 2 min",now).map {it.goal!!}
            try {repo.createGoals(listOf(gs[0],gs[1].copy(target=-1.0)));fail("invalid batch accepted")} catch(_:IllegalArgumentException) {}
            assertTrue(repo.backup().entries.isEmpty())
            repo.createGoals(gs)
            try {repo.createGoals(listOf(gs[0],gs[1].copy(id="new")));fail("duplicate accepted")} catch(_:IllegalArgumentException) {}
            assertEquals(2,repo.backup().entries.size)
            val changed=gs[0].copy(target=20.0,status=GoalStatus.PAUSED,modified=now+1)
            repo.put("goal",changed.id,Codec.json.encodeToString(changed))
            val history=repo.goalHistory(changed.id)
            assertEquals(2,history.size);assertEquals(changed,history.first().goal)
            val backup=repo.backup();repo.reset();repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            assertEquals(history,repo.goalHistory(changed.id))
        } finally {db.close()}
    }
    @Test fun ConcurrentCoachEditsMergeIntoLatestSettingsAndInvalidRestorePreservesDatabase()=runBlocking {
        val db=database();val repo=Repository(db)
        try {
            val now=System.currentTimeMillis()
            val initial=Settings(easyPace=390)
            repo.put("settings","preferences",Codec.json.encodeToString(initial))
            coroutineScope {
                launch(Dispatchers.Default) {repo.updateCoach {it.copy(coachMaxMinutes=30)}}
                launch(Dispatchers.Default) {repo.updateCoach {it.copy(coachPreferredQuality="run",coachPreferenceAt=now)}}
            }
            val s=Snapshot(repo.visible.first(),true).settings
            assertEquals(390,s.easyPace);assertEquals(30,s.coachMaxMinutes);assertEquals("run",s.coachPreferredQuality)
            val before=repo.backup()
            val invalid=before.copy(entries=listOf(Entry("bad","preferences","settings",now,now,"UTC",Codec.json.encodeToString(s.copy(coachMaxMinutes=0)),null,false)))
            try {repo.restore(invalid);fail("invalid backup accepted")} catch(_:IllegalArgumentException) {}
            assertEquals(before.entries,repo.backup().entries)
            repo.reset();repo.restore(before)
            assertEquals(s,Snapshot(repo.visible.first(),true).settings)
        } finally {db.close()}
    }
    @Test fun SnapshotSharesDecodedCollectionsForLargeHistoriesAndDoesNotCacheAcrossRevisions() {
        val now=System.currentTimeMillis()
        val entries=(0 until 3000).map {n ->
            val a=Activity("a$n","run",now-n*1000L,"UTC",duration=600,sources=emptyList())
            Entry("e$n",a.id,"activity",a.at,a.at,"UTC",Codec.json.encodeToString(a),null,false)
        }
        val state=Snapshot(entries,true)
        assertEquals(3000,state.activities.size);assertSame(state.activities,state.activities)
        val changed=state.copy(entries=entries.drop(1))
        assertEquals(2999,changed.activities.size);assertEquals(3000,state.activities.size)
        assertFalse(changed.activities.any {it.id=="a0"})
    }
    @Test fun GoalHistoryPagesRemainOrderedWithoutLoadingTheWholeJournal()=runBlocking {
        val db=database();val repo=Repository(db)
        try {
            val now=System.currentTimeMillis()
            val base=Goal("many","Objectif révisé","grip","general_grip",null,"qualité",1.0,null,GoalStatus.ACTIVE,now,now)
            repeat(45) {n->repo.put("goal",base.id,Codec.json.encodeToString(base.copy(notes="révision $n",modified=now+n)),now+n)}
            val first=repo.goalHistory(base.id,0,20);val second=repo.goalHistory(base.id,20,20);val third=repo.goalHistory(base.id,40,20)
            assertEquals(20,first.size);assertEquals(20,second.size);assertEquals(5,third.size)
            val all=first+second+third
            assertEquals(45,all.map {it.event}.distinct().size)
            assertEquals("révision 44",all.first().goal.notes);assertEquals("révision 0",all.last().goal.notes)
        } finally {db.close()}
    }
}
