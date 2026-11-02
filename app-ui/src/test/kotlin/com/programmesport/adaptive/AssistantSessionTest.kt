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

/**
 * Le tour de l'Assistant tel que l'application l'exécute et l'enregistre : moteur d'abord,
 * modèle ensuite, journal jamais sans revue.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], application=TestSportApplication::class)
class AssistantSessionTest {

    private class Fake(val answer: (ChatConversation, String) -> ChatReply) : LocalChatBackend {
        override val modelId = "fixture"
        var seenMessage: String? = null
        var seenConversation: ChatConversation? = null
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            seenConversation = conversation; seenMessage = message
            return answer(conversation, message).also { reply -> reply.text.chunked(8).forEach(onChunk) }
        }
    }

    private fun <T> withRepo(block: suspend (Repository) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }

    @Test fun disabledHealthConsentWithholdsJournalMeasurementsFromPrewarmAndActualModelTurn() = withRepo { repo ->
        val pack = ContentPack.load()
        val now = System.currentTimeMillis()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = false)))
        listOf("sleep", "rhr", "hrv", "steps", "unknown_supplier_measure").forEachIndexed { i, metric ->
            val observation = Observation("synthetic-private-$i", metric, 7.125 + i, "synthetic-unit", now - 1_000,
                "UTC", Source(Origin.IMPORTED, "SYNTHETIC_PRIVATE_SOURCE", "synthetic-$i", now))
            repo.put("observation", observation.id, Codec.json.encodeToString(observation))
        }
        val denied = Snapshot(repo.current(), true)
        val warmed = assistantConversation(repo, denied, pack, "synthetic-thread", now)
        assertFalse(warmed.preface.contains("synthetic-unit"))
        assertFalse(warmed.preface.contains("SYNTHETIC_PRIVATE_SOURCE"))
        val backend = Fake { _, _ -> ChatReply("Je peux expliquer la récupération.") }
        interpretAssistant(repo, denied, pack, backend, "Analyse ma récupération et mon sommeil", "synthetic-thread")
        assertFalse(backend.seenConversation!!.preface.contains("synthetic-unit"))
        assertFalse(backend.seenMessage!!.contains("synthetic-unit"))
        assertFalse(backend.seenMessage!!.contains("SYNTHETIC_PRIVATE_SOURCE"))
        assertEquals(5, denied.observations.size)
        assertEquals(5, repo.current().count { it.kind == "observation" })
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = true)))
        val allowedState = Snapshot(repo.current(), true)
        val allowed = assistantConversation(repo, allowedState, pack, "synthetic-thread", now)
        assertFalse(allowed.preface, allowed.preface.contains("synthetic-unit"))
        interpretAssistant(repo, allowedState, pack, backend, "Analyse ma récupération et mon sommeil", "synthetic-thread")
        assertTrue(backend.seenMessage!!, backend.seenMessage!!.contains("synthetic-unit"))
        assertTrue(backend.seenMessage!!, backend.seenMessage!!.contains("SYNTHETIC_PRIVATE_SOURCE"))
        assertNotEquals(warmed.key, allowed.key)
    }

    @Test fun unrelatedConversationSurvivesHealthRevocationButAReusedPrivateContextStaysProtected() = withRepo { repo ->
        val pack=ContentPack.load();val now=System.currentTimeMillis()
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
        val observation=Observation("SYNTHETIC-private","sleep",7.125,"SYNTHETIC-unit",now-1000,"UTC",
            Source(Origin.IMPORTED,"SYNTHETIC-health","SYNTHETIC-record",now))
        repo.put("observation",observation.id,Codec.json.encodeToString(observation))
        val allowed=Snapshot(repo.current(),true)
        val backend=Fake { _,_->ChatReply("La lumière est diffusée par les molécules de l’air.") }
        val general=interpretAssistant(repo,allowed,pack,backend,"Pourquoi le ciel est bleu ?","general")
        assertEquals(false,general.turn.healthContextUsed)
        assertFalse(backend.seenMessage!!.contains("SYNTHETIC-unit"))
        val next=interpretAssistant(repo,allowed,pack,backend,"Merci !","general")
        assertEquals(false,next.turn.healthContextUsed)
        val denied=allowed.copy(entries=allowed.entries.filterNot {it.kind=="settings"} + repo.current().first {it.kind=="settings"}.copy(
            payload=Codec.json.encodeToString(Settings(assistantHealthAccess=false))))
        val replay=assistantConversation(repo,denied,pack,"general",now+3*86400000L)
        assertTrue(replay.replay.any {it.second==general.turn.answer})
        assertTrue(replay.replay.none {it.second.contains("Contexte Santé précédent non transmis")})
        val health=interpretAssistant(repo,allowed,pack,backend,"Analyse ma récupération et mon sommeil","private")
        assertEquals(true,health.turn.healthContextUsed)
        val follow=interpretAssistant(repo,allowed,pack,backend,"Merci !","private")
        assertEquals(true,follow.turn.healthContextUsed)
        assertTrue(AssistantModelPrivacy.history(listOf(follow.turn),false).single().answer.contains("Contexte Santé précédent non transmis"))
        assertEquals(observation,Snapshot(repo.current(),true).observations.single())
    }

    @Test fun `confirmation is atomic, keeps the answer, and cannot replay the same turn`() = withRepo { repo ->
        val pack = ContentPack.load()
        val reply = interpretAssistant(repo, Snapshot(emptyList(), true), pack, null, "J’ai mal à l’épaule", "thread")
        assertTrue(reply.turn.actions.any { it.kind == AssistantActions.REVIEW })
        val proposal = assistantProposalFor(repo, Snapshot(emptyList(), true), pack, reply.turn)
        assertEquals("la revue reconstruite après réouverture est celle du tour", reply.proposal.intents, proposal.intents)
        repo.confirmAssistant(proposal, pack, turnId = reply.turn.id)
        val stored = repo.conversation("thread").single()
        assertTrue(stored.confirmed)
        assertTrue("la réponse lue reste dans le fil", stored.answer.isNotBlank() && stored.receipt.contains("enregistrées"))
        assertTrue("le bouton « Enregistrer » ne peut pas rejouer l'écriture", stored.actions.none { it.kind == AssistantActions.REVIEW })
        var rejected = false
        try { repo.confirmAssistant(proposal, pack, turnId = reply.turn.id) } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected)
        assertEquals(1, repo.current().count { it.kind == "pain" })
    }

    @Test fun `conversation retrieval remains isolated beyond the latest global turns`() = withRepo { repo ->
        for (i in 0..35) {
            val turn = AssistantTurn("turn-$i", if (i < 4) "original" else "other", 1000L + i, "Question $i", "Réponse $i", "fixture")
            repo.put("assistant_turn", turn.id, Codec.json.encodeToString(AssistantTurn.serializer(), turn), turn.at)
        }
        assertEquals(listOf("turn-2", "turn-3"), repo.conversation("original", 2).map { it.id })
        assertEquals(30, repo.conversation("other").size)
        assertEquals(32, repo.conversationTurnCount("other"))
    }

    @Test fun `a long thread keeps counting every turn, so the model conversation is reused past twelve`() = withRepo { repo ->
        for (i in 0 until 15) {
            val turn = AssistantTurn("t-$i", "long", 1000L + i, "Message $i", "Réponse $i", "fixture")
            repo.put("assistant_turn", turn.id, Codec.json.encodeToString(AssistantTurn.serializer(), turn), turn.at)
        }
        val described = assistantConversation(repo, Snapshot(emptyList(), true), ContentPack.load(), "long", System.currentTimeMillis())
        assertEquals(15, described.turnCount)
        assertEquals(AssistantConversationPrompt.REPLAYED_TURNS, described.replay.size)
        val fake = Fake { _, _ -> ChatReply("D'accord.") }
        interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), fake, "Merci !", "long")
        assertEquals("le tour envoie le même compte que la préparation", 15, fake.seenConversation!!.turnCount)
    }

    @Test fun `the model claiming a write creates nothing and its sentence is not shown`() = withRepo { repo ->
        val fake = Fake { _, _ -> ChatReply("C'est noté, j'ai enregistré ta douleur à l'épaule. Ménage-la aujourd'hui.") }
        val reply = interpretAssistant(repo, Snapshot(repo.visible.first(), true), ContentPack.load(), fake, "J’ai mal à l’épaule", "conversation")
        assertFalse(reply.turn.answer, reply.turn.answer.contains("enregistré"))
        assertTrue(reply.turn.engineReport.checks.any { it.cause == AssistantCheckCause.SAFETY })
        val current = repo.visible.first()
        assertTrue(current.none { it.kind == "pain" })
        assertEquals(1, current.count { it.kind == "assistant_turn" })
    }

    @Test fun `the exact engine result is stored without model generation or unverified chunks`() = withRepo { repo ->
        val fake = Fake { _, _ -> ChatReply("Il te faut 1 h 08 min 15 s pour 15 km à 4:33/km.") }
        val chunks = mutableListOf<String>()
        val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), fake,
            "Combien de temps pour 15 km à 4:33/km ?", "calc") { chunks += it }
        assertNull(fake.seenMessage)
        assertTrue(chunks.isEmpty())
        assertEquals(AssistantEngine.DETERMINISTIC, reply.turn.engineReport.engine)
        assertEquals(reply.plan.fallback, repo.conversation("calc").single().answer)
        assertTrue(repo.conversation("calc").single().engineFacts.any { it.contains("1 h 08 min 15 s") })
    }

    @Test fun `without a model the engine answers, and says why in the diagnostics`() = withRepo { repo ->
        val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), null,
            "Combien de temps pour 15 km à 4:33/km ?", "calc")
        assertTrue(reply.turn.answer, reply.turn.answer.contains("1 h 08 min 15 s"))
        assertEquals(AssistantFallbackReason.COMPUTED_ANSWER, reply.turn.engineReport.reason)
        assertEquals("moteur", reply.turn.model)
    }

    @Test fun `a timeout falls back on the engine sentence without losing the turn`() = withRepo { repo ->
        val fake = Fake { _, _ -> throw LocalInferenceUnavailable(AssistantFallbackReason.TIMEOUT, "Aucune réponse en 60 s.") }
        val reply = interpretAssistant(repo, Snapshot(emptyList(), true), ContentPack.load(), fake, "Adapte ma séance.", "t")
        assertEquals(AssistantFallbackReason.TIMEOUT, reply.turn.engineReport.reason)
        assertTrue(reply.turn.answer.isNotBlank())
        assertTrue(turnDiagnostic(reply.turn), turnDiagnostic(reply.turn).contains("Aucune réponse en 60 s."))
        assertEquals(1, repo.conversation("t").size)
    }

    @Test fun `alors refers to the goal named in the previous turn`() = withRepo { repo ->
        val pack = ContentPack.load()
        val fake = Fake { _, _ -> ChatReply("Voici ton plan.") }
        interpretAssistant(repo, Snapshot(emptyList(), true), pack, fake, "Je vise 10 km en 35 minutes.", "ref")
        val second = interpretAssistant(repo, Snapshot(emptyList(), true), pack, fake, "Alors prépare-moi un plan.", "ref")
        assertEquals(AssistantTopic.PLAN_REQUEST, second.plan.topic)
        assertTrue(fake.seenMessage!!, fake.seenMessage!!.contains("10 km en 35 min"))
        assertEquals(1, fake.seenConversation!!.turnCount)
    }
    @Test fun onlineWithoutSeparateHealthConsentWithholdsArchiveFactsEvenWhenLocalHealthAccessIsEnabled() = withRepo { repo ->
        val pack=ContentPack.load();val now=System.currentTimeMillis()
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true,localAssistantEnabled=false)))
        val observation=Observation("SYNTHETIC-online-private","sleep",7.125,"SYNTHETIC_PRIVATE_ONLINE_UNIT",now-1000,
            "UTC",Source(Origin.IMPORTED,"SYNTHETIC_PRIVATE_ONLINE_SOURCE","SYNTHETIC-record",now))
        repo.put("observation",observation.id,Codec.json.encodeToString(observation))
        val state=Snapshot(repo.current(),true)
        val backend=Fake { _,_->ChatReply("Je peux expliquer la récupération sans lire tes archives.") }
        interpretAssistant(repo,state,pack,backend,"Analyse ma récupération et mon sommeil","SYNTHETIC-online-thread",
            cloudEnabled=true,forbidHealth=true)
        assertNotNull("le mode en ligne fonctionne même si le modèle local est désactivé",backend.seenConversation)
        val sent=backend.seenConversation.toString()+backend.seenMessage
        assertFalse(sent,sent.contains("SYNTHETIC_PRIVATE_ONLINE_UNIT"))
        assertFalse(sent,sent.contains("SYNTHETIC_PRIVATE_ONLINE_SOURCE"))
        assertEquals(observation,Snapshot(repo.current(),true).observations.single())
    }

    @Test fun cloudConsentDenialAlsoRemovesTheArchiveConnectorBeforeModelExecution() = withRepo { repo ->
        val pack=ContentPack.load()
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
        var reads=0
        val health=object:ExternalTool {
            override val spec=ToolSpec("lire_sante","SYNTHETIC archive",kotlinx.serialization.json.JsonObject(emptyMap()))
            override suspend fun run(arguments:kotlinx.serialization.json.JsonObject):ToolOutput {
                reads++;return ToolOutput("SYNTHETIC_PRIVATE_HEALTH")
            }
        }
        val backend=object:LocalChatBackend {
            override val modelId="SYNTHETIC-tools"
            override val supportsTools=true
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                val box=conversation.toolbox!!
                assertFalse(box.specs.any {it.name=="lire_sante"})
                assertTrue(box.execute("lire_sante","{}").startsWith("Outil inconnu"))
                return ChatReply("Je peux expliquer le fonctionnement de l’application.")
            }
        }
        interpretAssistant(repo,Snapshot(repo.current(),true),pack,backend,"Explique le fonctionnement de cette application",
            "SYNTHETIC-denied",cloudEnabled=true,forbidHealth=true,externalTools=listOf(health))
        assertEquals(0,reads)
        assertTrue(repo.current().all {it.kind in setOf("settings","assistant_turn")})
    }

}
