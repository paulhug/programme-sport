package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Application entry point, canonical tool and persistence; synthetic HTTP only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class CloudApplicationFlowTest {
    private class Store:CloudBudgetStore {
        var state=CloudBudgetState()
        override fun read()=state
        override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision)return false
            state=next;return true
        }
    }
    private class Wire(private val body:String):HttpURLConnection(URL("https://fixture.invalid")) {
        val sent=ByteArrayOutputStream()
        override fun getOutputStream()=sent
        override fun getInputStream()=ByteArrayInputStream(body.toByteArray())
        override fun getResponseCode()=200
        override fun connect(){};override fun disconnect(){};override fun usingProxy()=false
    }
    @Test fun naturalQuestionUsesRoutingCanonicalToolsAndPersistsOnlyTheConversation()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val now=System.currentTimeMillis()
            val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(10_000.0,2400.0,now+63*86400000L),now,"SYNTHETIC-goal")
            repo.put("goal",goal.id,Codec.json.encodeToString(Goal.serializer(),goal))
            val before=repo.current();val store=Store();val ledger=CloudBudgetLedger(store).apply {setCeiling(10_000_000)}
            val first="""data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"SYNTHETIC-read","function":{"name":"lire_objectifs","arguments":"{}"}},{"index":1,"id":"SYNTHETIC-write","function":{"name":"preparer_pause_objectif","arguments":"{\"id\":\"SYNTHETIC-goal\"}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":900,"completion_tokens":50}}

data: [DONE]
"""
            val answer="Tu peux travailler la régularité de tes appuis sans changer ton objectif."
            val second="""data: {"choices":[{"delta":{"content":"$answer"},"finish_reason":"stop"}],"usage":{"prompt_tokens":1100,"completion_tokens":25}}

data: [DONE]
"""
            val wires=mutableListOf<Wire>();var others=0;var arbitrations=0
            val cloud=MistralChatBackend({"SYNTHETIC_NOT_A_REAL_KEY"},ledger,connect={Wire(if(wires.isEmpty())first else second).also {wires+=it}})
            val routed=DualCloudBackend(cloud,{CloudRouting.Budget(true,0.0)}, {others++;null},{CloudRouting.Budget(false,1.0)},null)
            val reply=interpretAssistant(repo,Snapshot(before,true),pack,routed,"Comment améliorer ma foulée ?","SYNTHETIC-flow",
                cloudEnabled=true,forbidHealth=true,arbiter={_,_->arbitrations++;IntentVerdict(IntentVerdict.Kind.QUESTION,false)})
            assertEquals(1,arbitrations);assertEquals(2,wires.size);assertEquals(0,others)
            val round2=wires[1].sent.toString()
            assertTrue(round2,round2.contains(goal.id)&&round2.contains(goal.name))
            // The write tool's own result must be a refusal: nothing is prepared for an unrequested change.
            val writeResult=Regex("\"tool_call_id\":\"SYNTHETIC-write\"[^}]*").find(round2)?.value.orEmpty()
            assertTrue("an unrequested write is refused by the canonical tool: $writeResult",
                writeResult.contains("Refusé") || writeResult.contains("aucune modification n’est préparée"))
            assertEquals(answer,reply.turn.answer)
            assertEquals(MistralProtocol.DEFAULT_MODEL,reply.turn.model)
            assertTrue(reply.turn.engineFacts.any {it.contains(goal.id)})
            assertTrue(reply.turn.actions.none {it.kind==AssistantActions.REVIEW})
            assertEquals(before,repo.current().filter {it.kind!="assistant_turn"})
            assertEquals(reply.turn.answer,repo.conversation("SYNTHETIC-flow").single().answer)
            assertEquals(MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL,900,50)+MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL,1100,25),store.state.spentMicros)
            assertTrue(store.state.reservations.isEmpty())
        } finally {db.close()}
    }
}
