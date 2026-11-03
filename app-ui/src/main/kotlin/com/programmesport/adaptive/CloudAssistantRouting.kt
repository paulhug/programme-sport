package com.programmesport.adaptive

import com.programmesport.*
import java.io.IOException

internal class CloudReplayBlocked(cause: Throwable) : IOException("Traitement fournisseur possible ; aucun nouvel envoi automatique.", cause)

/**
 * D-27 — l'aiguillage à deux fournisseurs : [CloudRouting] choisit l'ordre selon le tour (exigeant ou courant) et
 * les plafonds ; chaque échec passe au suivant, puis au modèle local. Rien n'est envoyé à un fournisseur sans clé.
 */
internal class DualCloudBackend(
    private val mistral: LocalChatBackend?,
    private val mistralBudget: () -> CloudRouting.Budget,
    private val claude: (String) -> LocalChatBackend?,
    private val claudeBudget: () -> CloudRouting.Budget,
    private val local: LocalChatBackend?,
) : LocalChatBackend {
    @Volatile private var lastModel: String = mistral?.modelId ?: local?.modelId ?: "aucun"
    override val modelId: String get() = lastModel
    override val supportsTools: Boolean get() = true

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        val mb = if (mistral == null) CloudRouting.Budget(false, 1.0) else mistralBudget()
        val cb = claudeBudget()
        // Pourquoi le cloud n'a pas répondu, dit sous la réponse : jamais un repli silencieux (campagne S25+, 01/11).
        val why = mutableListOf<String>()
        if (mistral == null) why += "Mistral : pas de clé ou à l'arrêt" else if (!mb.available) why += "Mistral : plafond atteint"
        if (!cb.available) why += "Claude : pas de clé, à l'arrêt ou plafond atteint"
        for (choice in CloudRouting.order(conversation.demanding, mb, cb)) {
            val backend = (if (choice.provider == CloudRouting.Provider.MISTRAL) mistral else claude(choice.model)) ?: continue
            var emitted = false
            try {
                return backend.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = backend.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted || e.cause is CloudReplayBlocked) throw e
                why += (e.message ?: "${choice.provider.name.lowercase()} indisponible")
            }
        }
        val reason = why.joinToString(" ; ").ifBlank { "aucun fournisseur en ligne" }
        val fallback = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "IA en ligne sans réponse ($reason) et aucun modèle sur le téléphone.")
        // Le modèle du téléphone n'a ni outils ni recherche web.
        val localMessage = conversation.offlineMessageProvider?.invoke() ?: conversation.offlineMessage ?: message
        return fallback.chat(conversation.copy(toolbox = null, webSearch = false, offlineMessage = null, offlineMessageProvider = null), localMessage, onChunk)
            .let { it.copy(stats = it.stats.copy(backend = "repli : $reason · ${it.stats.backend}")) }.also { lastModel = fallback.modelId }
    }

    override fun forget() { local?.forget() }
}

/**
 * L'aiguillage D-25 : en ligne d'abord quand l'interrupteur est actif et la clé présente ; au moindre échec
 * (réseau, clé refusée, plafond atteint), le modèle local reprend le même tour. Hors ligne, le local seul.
 */
internal class RoutedChatBackend(private val cloud: LocalChatBackend?, private val local: LocalChatBackend?) : LocalChatBackend {
    @Volatile private var lastModel: String = cloud?.modelId ?: local?.modelId ?: "aucun"
    override val modelId: String get() = lastModel
    override val supportsTools: Boolean get() = cloud != null

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        if (cloud != null) {
            var emitted = false
            try {
                return cloud.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = cloud.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted || local == null || e.cause is CloudReplayBlocked) throw e
            }
        }
        val backend = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucun modèle disponible.")
        val localMessage = conversation.offlineMessageProvider?.invoke() ?: conversation.offlineMessage ?: message
        return backend.chat(conversation.copy(toolbox = null, webSearch = false, offlineMessage = null, offlineMessageProvider = null), localMessage, onChunk).also { lastModel = backend.modelId }
    }

    override fun forget() { local?.forget() }
}



