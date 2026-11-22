package com.programmesport.adaptive

import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.LocalChatBackend
import com.programmesport.LocalInferenceUnavailable

/**
 * V1.1 lot 2 — les modèles du téléphone dans l'ordre : Gemma d'abord, Gemini Nano ensuite.
 * Le second ne répond que si le premier n'a pas pu démarrer (absent, mémoire, fichier altéré) et
 * n'a encore rien écrit : une réponse commencée n'est jamais doublée par un autre modèle.
 */
internal class LocalChain(private val first: LocalChatBackend, private val second: LocalChatBackend?) : LocalChatBackend {
    @Volatile private var current: LocalChatBackend = first
    override val modelId: String get() = current.modelId

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        current = first
        var wrote = false
        return try {
            first.chat(conversation, message) { wrote = true; onChunk(it) }
        } catch (unavailable: LocalInferenceUnavailable) {
            val next = second
            if (wrote || next == null) throw unavailable
            current = next
            next.chat(conversation, message, onChunk)
        }
    }

    override fun forget() { first.forget(); second?.forget() }
}
