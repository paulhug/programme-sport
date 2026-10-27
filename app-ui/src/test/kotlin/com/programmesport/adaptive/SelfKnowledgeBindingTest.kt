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
