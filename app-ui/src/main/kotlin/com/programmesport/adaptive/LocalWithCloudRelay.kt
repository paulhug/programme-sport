package com.programmesport.adaptive

import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.LocalChatBackend

/**
 * Mode Auto : le modèle du téléphone répond d'abord. S'il échoue (moteur indisponible, délai dépassé) ou s'il refuse à tort
 * (« pas d'accès », « pas de connexion »), l'IA en ligne reprend la même demande dans le même tour ; la réponse ratée n'est
 * jamais montrée ni écrite : le début du texte local est retenu le temps de le vérifier. Demande du propriétaire, 19/11.
 */
internal class LocalWithCloudRelay(
    private val local: LocalChatBackend,
    private val online: () -> LocalChatBackend?,
    private val noteFr: String = "Réponse complétée par l'IA en ligne.",
) : LocalChatBackend {
    @Volatile private var current: LocalChatBackend = local
    override val modelId: String get() = current.modelId

    companion object {
        private const val HOLD = 220
        private val REFUSAL = Regex("(?i)(je n'ai pas acc[eè]s|je n.ai pas d.acc[eè]s|pas de connexion|sans connexion|je ne peux pas (acc[eé]der|me connecter|consulter)|" +
            "je n'ai pas la possibilit[eé] de (consulter|v[ée]rifier|acc[eé]der)|je ne dispose pas d'acc[eè]s|en tant que mod[eè]le local|je ne sais pas|je ne connais pas|je ne suis pas en mesure|je ne peux pas (te |vous )?(donner|fournir|calculer|proposer|trouver|r[ée]pondre)|il m.est impossible|je n.ai pas (cette|d.)information)")
        fun refusal(text: String): Boolean = REFUSAL.containsMatchIn(text.take(400))
    }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        current = local
        val held = StringBuilder(); var released = false
        val reply = try {
            local.chat(conversation, message) { chunk ->
                if (released) { onChunk(chunk); return@chat }
                held.append(chunk)
                if (held.length >= HOLD && !refusal(held.toString())) { released = true; onChunk(held.toString()) }
            }
        } catch (c: kotlinx.coroutines.CancellationException) {
            if (!c.javaClass.name.endsWith("TimeoutCancellationException")) throw c
            null
        } catch (_: com.programmesport.LocalInferenceUnavailable) { null }
        if (reply != null && !refusal(reply.text)) { if (!released) onChunk(held.toString()); return reply }
        // Un texte déjà montré ne se retire pas : on garde la réponse locale plutôt que d'en afficher deux.
        if (released && reply != null) return reply
        val next = online() ?: return reply ?: throw com.programmesport.LocalInferenceUnavailable(
            com.programmesport.AssistantFallbackReason.ENGINE_START_FAILED, "Modèle du téléphone indisponible et IA en ligne non disponible.")
        current = next
        val relayed = next.chat(conversation, message, onChunk)
        val note = "\n\n($noteFr)"; onChunk(note)
        return relayed.copy(text = relayed.text + note)
    }

    override fun forget() { local.forget() }
}
