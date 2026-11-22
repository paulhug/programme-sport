package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fresh file-backed repositories + cancelled runtime, not OS process death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ColdRepositoryRecoveryTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun open(name:String)=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
    @Test fun assistantRecoversCommittedHistoryAndViewportButNeverPromotesAnUncommittedStream()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        try {
            val repo=Repository(db);val old=AssistantTurn("synthetic-turn","synthetic-thread",1000,"SYNTHETIC question","SYNTHETIC réponse","fixture")
            repo.put("assistant_turn",old.id,Codec.json.encodeToString(old),old.at)
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=true)))
            val state=Snapshot(repo.current(),true);val chunk=CompletableDeferred<Unit>()
            val backend=object:LocalChatBackend {
                override val modelId="SYNTHETIC interrupted runtime"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                    onChunk("SYNTHETIC transient fragment");chunk.complete(Unit);awaitCancellation()
                }
            }
            val job=launch(Dispatchers.Default) {interpretAssistant(repo,state,ContentPack.load(),backend,"Explique les étoiles.",old.conversation)}
            withTimeout(10000) {chunk.await()};job.cancelAndJoin()
            assertEquals(listOf(old),repo.conversation(old.conversation))
            val marker=AssistantViewport(old.id,17,30,false,10000)
            AssistantViewportStore(context).save(old.conversation,marker)
            // Explicit preference checkpoint; verify the serialized payload, not just Compose memory.
            val preferences=context.getSharedPreferences("assistant-viewport",Context.MODE_PRIVATE)
            assertTrue(preferences.edit().commit())
            val values=preferences.all.values.filterIsInstance<String>()
            assertTrue(values.none {it.contains(old.userText)||it.contains(old.answer)||it.contains("transient fragment")})
            val encoded=values.map {Codec.json.decodeFromString<AssistantViewport>(it)}.single {it.anchor==old.id}
            assertEquals(marker.anchor,AssistantViewportPolicy.restore(encoded,10001)!!.anchor)
            assertNull(AssistantViewportPolicy.restore(encoded,10000+3*24*60*60*1000L))
            assertEquals(old.id,encoded.historical!!.anchor)
            db.close();db=open(name);val fresh=Repository(db)
            assertEquals(listOf(old),fresh.conversation(old.conversation))
            val replay=assistantConversation(fresh,Snapshot(fresh.current(),true),ContentPack.load(),old.conversation,System.currentTimeMillis())
            assertEquals(1,replay.turnCount);assertTrue(replay.replay.any {it.first.contains(old.userText)&&it.second.contains(old.answer)})
            assertEquals(encoded,AssistantViewportStore(context).load(old.conversation))
        } finally {db.close();context.deleteDatabase(name)}
    }
    @Test fun voluntaryStreamingStopCommitsItsActualResultAndRebuildsTheRuntimeFromThatResult()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        try {
            val repo=Repository(db);repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=true)))
            val backend=object:LocalChatBackend {
                override val modelId="SYNTHETIC stopped"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                    onChunk("Les étoiles produisent de la lumière.");return ChatReply("Les étoiles produisent de la lumière.",stopped=true)
                }
            }
            val reply=interpretAssistant(repo,Snapshot(repo.current(),true),ContentPack.load(),backend,"Explique les étoiles.","synthetic-stopped")
            assertTrue(reply.stopped);assertTrue(reply.turn.engineReport.detail.contains("interrompue"))
            db.close();db=open(name);val fresh=Repository(db)
            assertEquals(reply.turn,fresh.conversation("synthetic-stopped").single())
            val description=assistantConversation(fresh,Snapshot(fresh.current(),true),ContentPack.load(),"synthetic-stopped",System.currentTimeMillis())
            assertEquals(1,description.turnCount);assertTrue(description.replay.any {it.second.contains(reply.turn.answer)})
        } finally {db.close();context.deleteDatabase(name)}
    }
    @Test fun confirmedOutdoorWaypointsSurviveColdReopenAndTemporaryUndoCannotAuthorizeOldGeometry()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        try {
            val xml="""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>SYNTHETIC route</name><trkseg><trkpt lat="44.66" lon="6.77"/><trkpt lat="44.67" lon="6.77"/><trkpt lat="44.68" lon="6.78"/></trkseg></trk></gpx>"""
            val original=GpxImport.parse(xml.toByteArray(),1000).single()
            val stops=listOf(RouteWaypoint("synthetic-b","SYNTHETIC B",original.points[1]),RouteWaypoint("synthetic-c","SYNTHETIC C",original.points[2]))
            val route=original.copy(waypoints=stops,shape=RouteShape.ORDERED)
            Repository(db).put("route",route.id,Codec.json.encodeToString(route),route.computedAt)
            val change=RouteWaypointEdits.replace(stops,"synthetic-b",stops[0].label,GeoPoint(44.671,6.771))
            val edited=change.after
            val undo=Codec.json.decodeFromString<RouteWaypointChange>(Codec.json.encodeToString(change))
            db.close();db=open(name);val stored=Repository(db).route(route.id)!!
            assertEquals(route,stored);assertEquals(stops.map {it.id},stored.waypoints.map {it.id})
            val controller=RouteController(scope,RouteService {error("SYNTHETIC no network request authorized")})
            assertNull(controller.state.value.selected)
            controller.showSaved(stored);assertEquals(route.id,controller.state.value.selected!!.id)
            controller.invalidate();assertNull(controller.state.value.selected)
            assertEquals(stops,undo.undo(edited))
            assertThrows(IllegalArgumentException::class.java) {undo.undo(edited.reversed())}
            assertEquals(stops,Repository(db).route(route.id)!!.waypoints)
            // Draft + undo live in SavedState, not in the durable route; absence of SavedState may discard them.
            assertTrue(Repository(db).backup().entries.all {it.kind=="route"})
        } finally {scope.cancel();db.close();context.deleteDatabase(name)}
    }
}
