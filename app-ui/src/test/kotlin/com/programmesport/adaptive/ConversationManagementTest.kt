package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Conversation threads must survive rename/archive without losing turns, and deletion must
 *  remove every turn of a long conversation, not just the first page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class ConversationManagementTest {
    @Test fun `renaming and archiving a conversation does not touch its turns`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val turn = AssistantTurn("turn-1", "conv-1", 1000L, "Bonjour", "Bonjour !", "fixture")
            repo.put("assistant_turn", turn.id, Codec.json.encodeToString(AssistantTurn.serializer(), turn), turn.at)

            assertNull(repo.conversationMeta("conv-1"))
            repo.setConversationMeta("conv-1", ConversationMeta(title = "Point hanche"))
            assertEquals("Point hanche", repo.conversationMeta("conv-1")?.title)
            assertEquals(1, repo.conversation("conv-1").size)

            repo.setConversationMeta("conv-1", ConversationMeta(title = "Point hanche", archived = true))
            assertTrue(repo.conversationMeta("conv-1")!!.archived)
            assertEquals(1, repo.conversation("conv-1").size)
        } finally { db.close() }
    }

    @Test fun searchFindsOldAnswersAndRenamedTitlesBeforePagingAndSeparatesArchives()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            repeat(125) { i->
                val turn=AssistantTurn("turn-$i","conv-$i",1000L+i,"Question $i",if(i==0)"Le mélèze perd ses aiguilles" else "Réponse $i","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(AssistantTurn.serializer(),turn),turn.at)
            }
            repo.setConversationMeta("conv-0",ConversationMeta("Randonnée d’été"))
            assertEquals("conv-0",repo.conversations(query="meleze",archived=false).single().id)
            assertEquals("conv-0",repo.conversations(query="ete",archived=false).single().id)
            repo.setConversationMeta("conv-0",ConversationMeta("Randonnée d’été",true))
            assertTrue(repo.conversations(query="meleze",archived=false).isEmpty())
            assertEquals("conv-0",repo.conversations(query="meleze",archived=true).single().id)
            assertEquals(11,repo.conversations(archived=false).size)
            assertTrue(repo.conversations(query="\" OR *",archived=false).isEmpty())
            // More than one raw batch of recent archived threads must not hide older results.
            for(i in 10..124) repo.setConversationMeta("conv-$i",ConversationMeta("Ancien $i",true))
            assertEquals(listOf("conv-7","conv-6","conv-5"),repo.conversations(offset=2,limit=3,archived=false).map { it.id })
            assertEquals("conv-0",repo.conversations(offset=115,limit=1,archived=true).single().id)
            repo.deleteConversation("conv-0")
            assertTrue(repo.conversations(query="meleze",archived=true).isEmpty())
        } finally { db.close() }
    }

    @Test fun `deleting a conversation removes every turn beyond the first page`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            for (i in 0 until 45) {
                val turn = AssistantTurn("turn-$i", "conv-long", 1000L + i, "Message $i", "Réponse $i", "fixture")
                repo.put("assistant_turn", turn.id, Codec.json.encodeToString(AssistantTurn.serializer(), turn), turn.at)
            }
            repo.setConversationMeta("conv-long", ConversationMeta(title = "Longue conversation"))
            assertEquals(45, repo.conversations().first { it.id == "conv-long" }.turnCount)

            repo.deleteConversation("conv-long")

            assertTrue(repo.conversation("conv-long", 100).isEmpty())
            assertNull(repo.conversationMeta("conv-long"))
            assertTrue(repo.conversations().none { it.id == "conv-long" })
            // Suppression effective (loi XI) : aucune version, aucune tombe, aucun texte ne reste.
            val rows = db.events().all()
            assertTrue("aucune ligne du fil ne reste", rows.none { it.kind == "assistant_turn" || it.entity == "conv-long" })
            assertTrue("aucun texte de message ne reste", rows.none { it.payload.contains("Message 1") })
        } finally { db.close() }
    }
}
