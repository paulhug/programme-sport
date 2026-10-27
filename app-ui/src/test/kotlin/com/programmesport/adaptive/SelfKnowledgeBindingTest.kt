package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class SelfKnowledgeBindingTest {
    @Test fun p8dRunningConclusionReachesTheSurfaceWithRevisionsAndWithoutWriting()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val now=1793102400000L
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            for(i in 0..3) {
                val at=now-(1L+i*8)*86400000
                repo.saveActivity(Activity("p8d-run-$i","run",at,"Europe/Paris",duration=1800L+i*60,distanceM=5000.0,
                    sources=listOf(Source(Origin.MANUAL,"SYNTHETIC running",at=at)),reviewState=ReviewState.VERIFIED))
            }
            val before=repo.current()
            val reading=SelfKnowledgeBinding.read(Snapshot(before,true),pack,now,ZoneId.of("Europe/Paris"))
            val series=reading.beliefs.single {it.statementFr.contains("Sorties de course à distance compatible")}
            assertTrue(series.statementFr.contains("Données insuffisantes") || series.statementFr.contains("Ce n'est pas une cause"))
            assertEquals((0..3).map {"activity:p8d-run-$it"}.toSet(),series.evidence.map {it.node.key}.toSet())
            assertTrue(series.evidence.all {it.labelFr.contains("révision") && !it.labelFr.contains("non fournie")})
            assertEquals(before,repo.current())
        } finally {db.close()}
    }

    @Test fun realGoalSourcesAreRecomputedAfterDeletionWithoutAnAnalyticalWrite()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val now=1793102400000L
            val goal=Goal("p8-goal","Objectif réel de test",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
            repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            val before=repo.current()
            val reading=SelfKnowledgeBinding.read(Snapshot(before,true),pack,now,ZoneId.of("Europe/Paris"))
            assertTrue(reading.beliefs.any {it.evidence.any {e->e.node.key=="goal:${goal.id}"}})
            assertEquals(before,repo.current())
            repo.delete("goal",goal.id)
            val deleted=repo.current()
            val after=SelfKnowledgeBinding.read(Snapshot(deleted,true),pack,now,ZoneId.of("Europe/Paris"))
            assertTrue(after.beliefs.none {it.evidence.any {e->e.node.key=="goal:${goal.id}"}})
            assertEquals(deleted,repo.current())
            assertTrue(reading.proposals.isEmpty());assertTrue(after.proposals.isEmpty())
        } finally {db.close()}
    }
}
