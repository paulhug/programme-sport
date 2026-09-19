package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], application=TestSportApplication::class)
class AssistantMemoryIntegrationTest {
    @Test fun `old facts remain retrievable while superseded values and SQL operators do not become authority`(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val old = Pain("old", "cheville", "gauche", null, 1_500_000_000_000L, "randonnée ancienne", setOf("zone"))
            repo.put("pain", old.id, Codec.json.encodeToString(old), old.at)
            assertEquals("old", repo.retrieveMemory(MemoryQuery("cheville", kinds=setOf("pain"))).single().entity)
            repo.put("pain", old.id, Codec.json.encodeToString(old.copy(zone="épaule")), old.at)
            assertTrue(repo.retrieveMemory(MemoryQuery("cheville", kinds=setOf("pain"))).isEmpty())
            assertEquals("old", repo.retrieveMemory(MemoryQuery("epaule", kinds=setOf("pain"))).single().entity)
            assertTrue(repo.retrieveMemory(MemoryQuery("epaule OR *", kinds=setOf("pain"))).isEmpty())
            assertThrows(IllegalArgumentException::class.java) { MemoryQuery(limit=10000) }
        } finally { db.close() }
    }

    @Test fun `large canonical history returns bounded pages without losing the oldest matching event`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val dao = db.events()
            db.withTransaction {
                repeat(10000) { index ->
                    val id = "history-$index"
                    val activity = Activity(id, if(index==0) "escaladeancienne" else "run", index.toLong()+1, "UTC", sources=emptyList())
                    dao.insert(EventRow(id,id,"activity",index.toLong()+1,index.toLong()+1,"UTC",Codec.json.encodeToString(activity),null,false))
                    dao.head(Head("activity:$id",id))
                }
            }
            val repo = Repository(db)
            assertEquals("history-0", repo.retrieveMemory(MemoryQuery("escaladeancienne")).single().entity)
            val first = repo.retrieveMemory(MemoryQuery(kinds=setOf("activity"),limit=25))
            val second = repo.retrieveMemory(MemoryQuery(kinds=setOf("activity"),limit=25,offset=25))
            assertEquals(25, first.size)
            assertEquals(25, second.size)
            assertTrue(first.map {it.id}.intersect(second.map {it.id}.toSet()).isEmpty())
        } finally { db.close() }
    }
}
