package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36], application=TestSportApplication::class)
class AssistantMemoryIntegrationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @Test fun `kilometre search uses canonical distance metadata and follows corrections`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            val a=Activity("run-15","run",1000,"UTC",distanceM=15100.0,sources=emptyList())
            repo.put("activity",a.id,Codec.json.encodeToString(a),a.at)
            val query=MemoryQuery.fromNaturalText("course 15 km")
            assertEquals(a.id,repo.retrieveMemory(query).single().entity)
            repo.put("activity",a.id,Codec.json.encodeToString(a.copy(distanceM=5000.0)),a.at)
            assertTrue(repo.retrieveMemory(query).isEmpty())
            assertEquals(a.id,repo.retrieveMemory(MemoryQuery.fromNaturalText("course 5 km")).single().entity)
            restoreOwner.attach(db)
            val backup=repo.backup();repo.restore(backup)
            assertEquals(a.id,repo.retrieveMemory(MemoryQuery.fromNaturalText("course 5 km")).single().entity)
        } finally {db.close()}
    }

    @Test fun `conversation pages retain old turns and resume only the chosen thread`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            repeat(27) {index ->
                val turn=AssistantTurn("turn-$index","old-thread",index.toLong()+1,"Question $index","Reçu","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
            }
            repeat(12) {index ->
                val turn=AssistantTurn("new-$index","thread-$index",100L+index,"Autre fil $index","Reçu","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
            }
            val pages=(0..2).flatMap {repo.conversation("old-thread",12,it*12)}
            assertEquals(27,pages.size)
            assertEquals(27,pages.map {it.id}.distinct().size)
            assertTrue(pages.all {it.conversation=="old-thread"})
            assertTrue(pages.any {it.id=="turn-0"})
            assertEquals("turn-26",repo.conversation("old-thread",4).last().id)
            val threads=repo.conversations(0,10)+repo.conversations(10,10)
            assertEquals(13,threads.size)
            assertEquals(13,threads.map {it.id}.distinct().size)
            assertEquals(27,threads.single {it.id=="old-thread"}.turnCount)
            assertEquals("thread-11",threads.first().id)
            restoreOwner.attach(db)
            val backup=repo.backup()
            repo.reset()
            assertTrue(repo.conversations().isEmpty())
            repo.restore(backup)
            assertEquals(27,repo.conversations(0,100).single {it.id=="old-thread"}.turnCount)
            assertEquals("Question 0",repo.conversation("old-thread",12,24).first().userText)
        } finally {db.close()}
    }

    @Test fun `dashboard excludes dense routes and chat while route metadata is paginated`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            val xml="""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Fixture publique</name><trkseg><trkpt lat="48.86" lon="2.35"/><trkpt lat="48.87" lon="2.35"/></trkseg></trk></gpx>"""
            val route=GpxImport.parse(xml.toByteArray(),1000).single()
            repeat(24) {i ->
                val next=route.copy(id="route-$i",name="Parcours $i",computedAt=1000L+i)
                repo.put("route",next.id,Codec.json.encodeToString(next),next.computedAt)
            }
            val turn=AssistantTurn("turn","thread",2000,"Question","Reçu","fixture")
            repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
            val a=Activity("a","run",3000,"UTC",sources=emptyList())
            repo.put("activity",a.id,Codec.json.encodeToString(a),a.at)
            assertEquals(listOf("activity"),repo.dashboard.first().map {it.kind})
            val first=repo.routeSummaries(0,10).first();val second=repo.routeSummaries(10,10).first()
            assertEquals(10,first.size);assertEquals(10,second.size)
            assertTrue(first.map {it.id}.intersect(second.map {it.id}.toSet()).isEmpty())
            assertEquals("route-23",first.first().id)
            assertEquals(route.points,repo.route("route-0")!!.points)
            assertEquals(26,repo.current().size)
        } finally {db.close()}
    }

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
