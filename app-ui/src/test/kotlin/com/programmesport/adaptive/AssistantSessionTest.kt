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
}
