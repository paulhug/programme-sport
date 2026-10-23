package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un tour complet, avec un modèle de substitution dont on contrôle la sortie : les trois issues
 * (réponse affichée, réponse écartée avec sa cause, modèle indisponible) et ce qui est réellement
 * envoyé au modèle.
 */
class AssistantTurnRunnerTest {

    private val profile = AssistantTestProfile
    private val instructions = ContentPack.assistantChatInstructions()

    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }

    private class Fake(private val reply: (ChatConversation, String) -> ChatReply) : LocalChatBackend {
        override val modelId = "substitut"
        var seenConversation: ChatConversation? = null
        var seenMessage: String? = null
        var forgotten = 0
        override fun forget() { forgotten++ }
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            seenConversation = conversation
            seenMessage = message
            val r = reply(conversation, message)
            r.text.chunked(7).forEach(onChunk)
            return r
        }
    }

    private fun run(text: String, backend: LocalChatBackend?, previous: List<AssistantTurn> = emptyList(), chunks: MutableList<String>? = null) =
        runSuspend {
            AssistantTurnRunner.run(text, profile.world(), previous, "conv", instructions, backend, modelEnabled = true,
                onChunk = { chunks?.add(it) })
        }

    @Test fun replyProvenanceDoesNotFollowALaterModelSelection() {
        val backend=object:LocalChatBackend {
            override var modelId="SYNTHETIC-requested"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                modelId="SYNTHETIC-next-selection"
                return ChatReply("On peut poursuivre ce sujet demain.",modelId="SYNTHETIC-verified-reply")
            }
            override fun forget()=Unit
        }
        assertEquals("SYNTHETIC-verified-reply",run("Parlons de littérature.",backend).report.modelId)
    }
    @Test fun legacyReplyAndFailureKeepTheIdentityAtRequestTime() {
        for(fails in listOf(false,true)) {
            val backend=object:LocalChatBackend {
                override var modelId="SYNTHETIC-requested"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                    modelId="SYNTHETIC-next-selection"
                    if(fails)throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST,"SYNTHETIC")
                    return ChatReply("On peut poursuivre ce sujet demain.")
                }
                override fun forget()=Unit
            }
            assertEquals("SYNTHETIC-requested",run("Parlons de littérature.",backend).report.modelId)
        }
    }

    @Test
    fun `sans modele, le moteur repond et dit pourquoi`() {
        val o = run("Combien de temps pour 15 km à 4:33/km ?", null)
        assertEquals(AssistantEngine.DETERMINISTIC, o.report.engine)
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED, o.report.reason)
        assertTrue(o.answer, o.answer.contains("1 h 08 min 15 s"))
        assertEquals("calcul distance, durée, allure", o.report.intent)
    }

    @Test
    fun `une reponse affichee telle quelle ne force aucune reconstruction`() {
        val fake = Fake { _, _ -> ChatReply("**Bonjour** ! Je vais bien.") }
        run("Bonjour, comment vas-tu ?", fake)
        assertEquals("un simple nettoyage de forme ne change pas le fond", 0, fake.forgotten)
    }

    @Test
    fun `le modele recoit le calcul du moteur et sa reponse est diffusee puis affichee`() {
        val fake = Fake { _, _ -> ChatReply("Il te faudra 1 h 08 min 15 s pour 15 km à 4:33/km. Bonne sortie !",
            ChatStats(backend = "GPU", firstTokenMs = 400, decodeTokens = 30, decodeTokensPerSecond = 18.0, conversationReused = true)) }
        val chunks = mutableListOf<String>()
        val o = run("Combien de temps pour 15 km à 4:33/km ?", fake, chunks = chunks)
        assertEquals(AssistantEngine.LOCAL_MODEL, o.report.engine)
        assertEquals("Il te faudra 1 h 08 min 15 s pour 15 km à 4:33/km. Bonne sortie !", o.answer)
        assertTrue(fake.seenMessage!!, fake.seenMessage!!.contains("NOTES DU COACH :"))
        assertFalse("le profil personnel ne reste pas figé dans la préface", fake.seenConversation!!.preface.contains("hanche"))
        assertTrue("la réponse arrive en plusieurs fragments", chunks.size > 3)
        assertEquals("GPU", o.report.backend)
        assertEquals(400, o.report.firstTokenMs)
        assertTrue(o.report.conversationReused)
    }

    @Test
    fun `une reponse entierement inventee est ecartee, avec sa cause et sa sortie brute`() {
        val brut = "Le moteur estime qu'il te faudrait environ 10 à 12 semaines."
        val o = run("Je vise 10 km en 35 minutes.", Fake { _, _ -> ChatReply(brut) })
        assertEquals(AssistantEngine.DETERMINISTIC, o.report.engine)
        assertEquals(AssistantFallbackReason.MODEL_OUTPUT_REJECTED, o.report.reason)
        assertTrue(o.report.detail, o.report.detail.contains("hallucination métier"))
        assertEquals(brut, o.report.rawOutput)
        assertTrue(o.report.checks.any { it.rule == "reply.ungrounded-number" })
        assertEquals("la réponse du moteur remplace celle du modèle", o.plan.fallback, o.answer)
    }

    @Test
    fun `une phrase inventee est retiree sans perdre le reste, et le tour suivant le dit au modele`() {
        val fake = Fake { _, _ ->
            ChatReply("Super objectif, ça fait 3:30/km. Compte 8 semaines de travail. Confirme-le avec le bouton.") }
        val o = run("Je vise 10 km en 35 minutes.", fake)
        assertEquals("plus de reconstruction coûteuse : 7,8 s mesurées au banc réel", 0, fake.forgotten)
        assertEquals(AssistantEngine.LOCAL_MODEL, o.report.engine)
        assertEquals("Super objectif, ça fait 3:30/km. Confirme-le avec le bouton.", o.answer)
        assertTrue(o.report.checks.single { it.rule == "reply.ungrounded-number" }.detail.contains("8 semaines"))

        val previous = listOf(profile.turn("Je vise 10 km en 35 minutes.", o.answer).copy(engineReport = o.report, engineFacts = o.plan.facts))
        val next = Fake { _, _ -> ChatReply("D'accord.") }
        run("Alors prépare-moi un plan.", next, previous)
        val correction = next.seenConversation!!.correction
        assertTrue(correction, correction.contains("« Super objectif, ça fait 3:30/km. Confirme-le avec le bouton. »"))
    }

    @Test
    fun `un delai depasse retombe sur le moteur avec la cause exacte`() {
        val o = run("Bonjour, comment vas-tu ?", Fake { _, _ ->
            throw LocalInferenceUnavailable(AssistantFallbackReason.TIMEOUT, "Aucune réponse en 60 s.") })
        assertEquals(AssistantFallbackReason.TIMEOUT, o.report.reason)
        assertTrue(o.report.detail, o.report.detail.contains("Aucune réponse en 60 s."))
        assertTrue(o.report.checks.single().blocking)
        assertTrue(o.answer.isNotBlank())
    }

    @Test
    fun `une generation interrompue garde ce qui a ete dit et le signale`() {
        val o = run("Bonjour, comment vas-tu ?", Fake { _, _ -> ChatReply("Bonjour ! Je vais très bien.", stopped = true) })
        assertTrue(o.stopped)
        assertEquals("Bonjour ! Je vais très bien." + AssistantTurnRunner.STOPPED_SUFFIX, o.answer)
    }

    @Test
    fun `la conversation rejoue les tours precedents et compte ceux deja echanges`() {
        val previous = listOf(
            profile.turn("Je vise 10 km en 35 minutes.", "Bel objectif : 3:30/km.").copy(engineFacts = listOf("Objectif compris : 10 km en 35 min, soit 3:30/km.")),
        )
        val fake = Fake { _, _ -> ChatReply("Voici le plan du moteur pour cet objectif.") }
        val o = run("Alors prépare-moi un plan.", fake, previous)
        assertEquals(AssistantTopic.PLAN_REQUEST, o.plan.topic)
        assertEquals(1, fake.seenConversation!!.turnCount)
        assertTrue(fake.seenConversation!!.replay.single().first.contains("10 km en 35 minutes"))
        assertTrue(fake.seenMessage!!, fake.seenMessage!!.contains("10 km en 35 min"))
    }
}
