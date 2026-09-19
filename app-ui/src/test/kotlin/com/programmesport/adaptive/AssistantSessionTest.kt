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
