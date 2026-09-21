package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], application=TestSportApplication::class)
class AssistantSessionTest {
    @Test fun `confirmation receipt is atomic and cannot replay the same turn`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load()
            val reply=interpretAssistant(repo,Snapshot(emptyList(),true),pack,null,"J’ai mal à l’épaule","thread")
            repo.confirmAssistant(reply.interpretation.proposal,pack,turnId=reply.turn.id)
            assertTrue(repo.conversation("thread").single().confirmed)
            var rejected=false
            try {repo.confirmAssistant(reply.interpretation.proposal,pack,turnId=reply.turn.id)} catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            assertEquals(1,repo.current().count {it.kind=="pain"})
        } finally {db.close()}
    }

    @Test fun `conversation retrieval remains isolated beyond the latest global turns`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            for(i in 0..35) {
                val turn=AssistantTurn("turn-$i",if(i<4) "original" else "other",1000L+i,"Question $i","Réponse $i","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(AssistantTurn.serializer(),turn),turn.at)
            }
            assertEquals(listOf("turn-2","turn-3"),repo.conversation("original",2).map {it.id})
            assertEquals(30,repo.conversation("other").size)
        } finally {db.close()}
    }

    @Test fun `model claiming a write does not create it and conversation uses a trusted receipt`() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            val backend=object: LocalLanguageBackend {
                override val modelId="fixture"
                override suspend fun interpret(system:String,request:String) = """{"tools":[{"name":"report_pain","arguments":{"zone":"épaule","intensity":null}}],"answer":"Tout est enregistré, douleur guérie."}"""
            }
            val reply=interpretAssistant(repo,Snapshot(repo.visible.first(),true),ContentPack.load(),backend,"J’ai mal à l’épaule","conversation")
            assertEquals(1,reply.interpretation.proposal.intents.size)
            assertFalse(reply.receipt.contains("guérie"))
            val current=repo.visible.first()
            assertTrue(current.none {it.kind=="pain"})
            assertEquals(1,current.count {it.kind=="assistant_turn"})
        } finally {db.close()}
    }

    @Test fun `bonjour greeting does not invoke heavy backend and returns friendly greeting`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            var backendInvoked = false
            val backend = object : LocalLanguageBackend {
                override val modelId = "test-backend"
                override suspend fun interpret(system: String, request: String): String {
                    backendInvoked = true
                    error("Backend should not be called for greeting")
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), backend, "bonjour", "conversation")
            assertFalse("Backend must not be invoked for greeting", backendInvoked)
            assertEquals("assistant-greeter", reply.interpretation.model)
            assertTrue("Intents must be empty", reply.interpretation.proposal.intents.isEmpty())
            assertTrue("Issues must be empty", reply.interpretation.proposal.issues.isEmpty())
            // The greeting is the reply now, not a receipt: a receipt is a technical summary
            // and must never stand in for what the assistant says (defect D of the diagnosis).
            assertTrue("The reply should be the greeting", reply.turn.answer.contains("Bonjour"))
            assertEquals("A greeting has no technical receipt", "", reply.turn.receipt)
            assertEquals(AssistantEngine.GREETING, reply.turn.engineReport.engine)
        } finally { db.close() }
    }

    @Test fun `backend timeout falls back to deterministic parsing without crashing`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val timingOutBackend = object : LocalLanguageBackend {
                override val modelId = "slow-backend"
                override suspend fun interpret(system: String, request: String): String {
                    kotlinx.coroutines.withTimeout(1L) {
                        kotlinx.coroutines.delay(50L)
                    }
                    return "never reached"
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), timingOutBackend, "J'ai mal à l'épaule gauche", "conversation")
            // The precise cause now lives on the turn's engine report rather than being encoded
            // in a model-name suffix, so a tester can read it on the device (point 1).
            assertTrue("Should fall back on timeout", reply.interpretation.model.contains("fallback"))
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertEquals(AssistantFallbackReason.TIMEOUT, reply.turn.engineReport.reason)
            assertEquals(1, reply.interpretation.proposal.intents.size)
            val pain = reply.interpretation.proposal.intents.filterIsInstance<AssistantIntent.PainReport>().first()
            // Identifiant canonique de zone (BodyLocation), pas le mot tel que tapé : c'est la
            // clé sur laquelle la carte corporelle, les zones adjacentes et les libellés sont
            // indexés. Le parseur rendait « épaule », qui ne correspondait à aucune de ces
            // tables — la douleur était enregistrée mais ne retrouvait jamais sa zone.
            assertEquals("epaule", pain.zone)
            assertTrue("La zone doit être une zone connue", BodyLocation.zones.containsKey(pain.zone))
            assertEquals("gauche", pain.side)
        } finally { db.close() }
    }

    @Test fun `backend out of memory falls back to deterministic parsing without crashing`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val oomBackend = object : LocalLanguageBackend {
                override val modelId = "oom-backend"
                override suspend fun interpret(system: String, request: String): String {
                    throw OutOfMemoryError("Native memory allocation failed")
                }
            }
            val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), oomBackend, "J'ai couru 10 km rpe 7", "conversation")
            assertTrue("Should fall back on OOM", reply.interpretation.model.contains("fallback"))
            assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
            assertEquals(1, reply.interpretation.proposal.intents.size)
            val run = reply.interpretation.proposal.intents.filterIsInstance<AssistantIntent.CompletedActivity>().first()
            assertEquals("run", run.sport)
            assertEquals(10000.0, run.distanceM!!, 0.01)
        } finally { db.close() }
    }
}

