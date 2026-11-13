package com.programmesport

import java.time.ZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test

/** D-30 : sans outils, le modèle du téléphone reçoit la fiche terrain vérifiée sur un sujet de terrain ; le cloud a l'outil. */
class OfflineFieldGuideTest {
    private fun <T> now(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return checkNotNull(result) { "le faux modèle répond de façon synchrone" }.getOrThrow()
    }
    private val pack = ContentPack.load()
    private val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(),
        now = 1_790_000_000_000, zone = ZoneId.of("Europe/Paris"))
    private class Capture(override val supportsTools: Boolean) : LocalChatBackend {
        override val modelId = "synthetic"
        val messages = mutableListOf<String>(); var offline: String? = null
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            messages += message; offline = conversation.offlineMessage
            return ChatReply("Fais bouillir l'eau 1 minute, 3 minutes au-dessus de 2 000 m : c'est dans Fiches terrain.")
        }
    }

    @Test fun thePhoneModelGetsTheVerifiedGuide() {
        val phone = Capture(supportsTools = false)
        val turn = now { AssistantTurnRunner.run("Comment rendre l'eau d'un torrent buvable ?", world, emptyList(), "t", "", phone, true) }
        val sent = phone.messages.single()
        assertTrue(sent, sent.contains("Fiche terrain vérifiée « Rendre l'eau buvable »"))
        assertTrue(sent.contains("3 minutes au-dessus de 2 000 m"))
        assertTrue("la fiche tient dans un petit contexte", sent.length < 4000)
        assertTrue("les chiffres de la fiche sont permis à la garde : ${turn.report.reason}", turn.answer.contains("3 minutes"))
    }

    @Test fun theCloudUsesItsToolButItsLocalFallbackCarriesTheGuide() {
        val cloud = Capture(supportsTools = true)
        now { AssistantTurnRunner.run("Comment rendre l'eau d'un torrent buvable ?", world, emptyList(), "t", "", cloud, true) }
        assertFalse(cloud.messages.single().contains("Fiche terrain vérifiée"))
        assertTrue(cloud.offline!!.contains("Fiche terrain vérifiée « Rendre l'eau buvable »"))
    }

    @Test fun anOrdinaryQuestionGetsNoGuide() {
        val phone = Capture(supportsTools = false)
        now { AssistantTurnRunner.run("Quelle est la capitale de l'Irlande ?", world, emptyList(), "t", "", phone, true) }
        assertFalse(phone.messages.single().contains("Fiche terrain"))
    }
}

class ContinuationTest {
    @Test fun followUpsAreContinuations() {
        listOf("detaille", "Détaille", "continue", "et ensuite ?", "oui", "explique plus").forEach { org.junit.Assert.assertTrue(it, AssistantBrevity.isContinuation(it)) }
        listOf("comment allumer un feu ?", "détaille ma séance de demain", "oui mais pour le vélo ?").forEach { org.junit.Assert.assertFalse(it, AssistantBrevity.isContinuation(it)) }
    }
}
