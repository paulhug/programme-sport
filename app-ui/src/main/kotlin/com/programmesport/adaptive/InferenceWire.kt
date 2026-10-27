package com.programmesport.adaptive

import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.ChatStats
import com.programmesport.InferenceBudget
import kotlinx.serialization.Serializable

/**
 * Ce qui traverse la frontière entre le processus de l'application et le processus isolé
 * `:inference`, sous forme de JSON dans les messages.
 *
 * Le profil mémoire voyage ENTIER, plafond du fichier compris : jusqu'à la 0.41 seul son
 * identifiant passait, et le processus d'inférence le relisait sans le plafond propre au fichier
 * de modèle — un profil plus large que le fichier pouvait donc empêcher le moteur de s'ouvrir.
 */
@Serializable
internal data class ChatConversationWire(
    val key: String,
    val preface: String,
    val replay: List<List<String>>,
    val turnCount: Int,
    val correction: String = "",
    /** Les résumés en lecture seule que l'outil `chercher_journal` peut rendre (loi XI). */
    val library: Map<String, String> = emptyMap(),
    val outputTokens: Int? = null,
) {
    fun toDomain() = ChatConversation(key, preface, replay.mapNotNull { if (it.size == 2) it[0] to it[1] else null }, turnCount, correction, library, outputTokens)

    companion object {
        fun of(c: ChatConversation) = ChatConversationWire(c.key, c.preface, c.replay.map { listOf(it.first, it.second) }, c.turnCount, c.correction, c.library, c.outputTokens)
    }
}

@Serializable
internal data class ChatReplyWire(
    val text: String,
    val stopped: Boolean = false,
    val backend: String = "",
    val firstTokenMs: Long = 0,
    val totalMs: Long = 0,
    val prefillTokens: Int = 0,
    val prefillTokensPerSecond: Double = 0.0,
    val decodeTokens: Int = 0,
    val decodeTokensPerSecond: Double = 0.0,
    val contextTokens: Int = 0,
    val conversationReused: Boolean = false,
    val hitOutputLimit: Boolean = false,
    val engineStartMs: Long = 0,
    val rawFirstSentenceMs: Long? = null,
    /** Pourquoi ce processeur : GPU éprouvé, ou GPU écarté et pour quelle raison. */
    val backendNote: String = "",
    /** Les recherches faites par le modèle pendant le tour, avec ce qu'elles ont rendu. */
    val searches: List<String> = emptyList(),
    val modelIdentity: InferenceModelIdentity? = null,
) {
    fun toDomain() = ChatReply(
        text = text,
        stopped = stopped,
        searches = searches,
        modelId = modelIdentity?.modelId,
        stats = ChatStats(
            backend = backend, firstTokenMs = firstTokenMs, totalMs = totalMs,
            prefillTokens = prefillTokens, prefillTokensPerSecond = prefillTokensPerSecond,
            decodeTokens = decodeTokens, decodeTokensPerSecond = decodeTokensPerSecond,
            contextTokens = contextTokens, conversationReused = conversationReused,
            hitOutputLimit = hitOutputLimit, engineStartMs = engineStartMs, rawFirstSentenceMs=rawFirstSentenceMs,
        ),
    )

    companion object {
        fun of(reply: ChatReply, note: String, identity: InferenceModelIdentity? = null) = ChatReplyWire(
            text = reply.text, stopped = reply.stopped, backend = reply.stats.backend,
            firstTokenMs = reply.stats.firstTokenMs, totalMs = reply.stats.totalMs,
            prefillTokens = reply.stats.prefillTokens, prefillTokensPerSecond = reply.stats.prefillTokensPerSecond,
            decodeTokens = reply.stats.decodeTokens, decodeTokensPerSecond = reply.stats.decodeTokensPerSecond,
            contextTokens = reply.stats.contextTokens, conversationReused = reply.stats.conversationReused,
            hitOutputLimit = reply.stats.hitOutputLimit, engineStartMs = reply.stats.engineStartMs, backendNote = note,
            searches = reply.searches,
            modelIdentity = identity, rawFirstSentenceMs=reply.stats.rawFirstSentenceMs,
        )
    }
}

/** Le résultat d'une préparation : le processeur retenu, et pourquoi. */
@Serializable
internal data class PrepareWire(val backend: String, val backendNote: String,
    val modelIdentity: InferenceModelIdentity? = null)

/** A turn may tighten, never enlarge, the user's inference profile. */
internal fun chatOutputLimit(conversation: ChatConversation, budget: InferenceBudget, requested: Int): Int {
    require(requested > 0 && (conversation.outputTokens == null || conversation.outputTokens!! > 0))
    return minOf(budget.maxOutputToken, requested, conversation.outputTokens ?: budget.maxOutputToken)
}
