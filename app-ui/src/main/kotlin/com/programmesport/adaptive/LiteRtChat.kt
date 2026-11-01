package com.programmesport.adaptive

import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.tool
import com.programmesport.AssistantConversationPrompt
import com.programmesport.AssistantFallbackReason
import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.ChatStats
import com.programmesport.JournalLookup
import com.programmesport.LocalInferenceUnavailable

/**
 * La conversation PERSISTANTE avec le moteur LiteRT-LM.
 *
 * ## Pourquoi ce fichier est en Kotlin pur
 *
 * Il n'importe rien d'Android. Le même fichier est compilé dans l'application (avec
 * `litertlm-android`) et dans le banc JVM de la CI (avec `litertlm-jvm`, même API, même version) :
 * ce que le banc mesure sur les vrais fichiers de modèle, c'est donc CE code — la reprise de
 * conversation, la reconstruction avec historique, la diffusion, l'interruption, les mesures.
 *
 * ## Ce qu'il change par rapport à la 0.41
 *
 * La 0.41 ouvrait une conversation neuve à chaque message et repréremplissait tout : c'est la plus
 * grande part de la minute mesurée sur Galaxy. Ici la conversation est gardée d'un tour à l'autre
 * tant que sa clé (fil + préface) et son nombre de tours correspondent à ce que l'application
 * décrit ; elle est reconstruite — préface plus derniers échanges — quand ce n'est plus le cas :
 * processus relancé, profil modifié, fenêtre presque pleine, génération interrompue.
 */
internal class LiteRtChat(
    /** Le moteur ouvert ; fermé par son propriétaire, jamais par cette classe. */
    internal val engine: Engine,
    /** « GPU » ou « CPU » : le processeur sur lequel [engine] a réellement été ouvert. */
    val backend: String,
    private val maxNumTokens: Int,
    private val maxOutputTokens: Int,
) : AutoCloseable {
    private val lock = Any()
    private var conversation: Conversation? = null
    private var key: String? = null
    private var seenTurns = -1
    private var liveOutputLimit = -1

    /** La conversation dont une génération est en cours, pour [cancel]. */
    @Volatile private var active: Conversation? = null

    /** La conversation vivante a-t-elle l'outil `chercher_journal` ? */
    private var liveTools = false

    /**
     * Les résumés du tour en cours, que l'outil lit. Mis à jour à chaque envoi : l'outil fait partie
     * de la préface préremplie, ses données non.
     */
    @Volatile private var library: Map<String, String> = emptyMap()
    private val searches = mutableListOf<String>()

    /**
     * `chercher_journal` : lecture seule dans [library], rien d'autre. Exécuté par LiteRT-LM au
     * milieu de la génération, sur le fil du moteur ; il ne lève jamais.
     */
    private val searchTool = object : OpenApiTool {
        override fun getToolDescriptionJsonString(): String = JournalLookup.TOOL_DESCRIPTION
        override fun execute(paramsJsonString: String): String {
            val result = JournalLookup.execute(library, paramsJsonString)
            synchronized(searches) { searches += "$paramsJsonString → $result" }
            return result
        }
    }

    /**
     * Prépare la conversation et PRÉREMPLIT sa préface, pendant que la personne écrit encore.
     * Rend vrai si une conversation conforme existait déjà.
     */
    fun prepare(described: ChatConversation): Boolean = synchronized(lock) { ensure(described, prefill = true) }

    private fun ensure(described: ChatConversation, prefill: Boolean): Boolean {
        val live = conversation
        val wantsTools = described.library.isNotEmpty()
        val outputLimit = com.programmesport.AssistantGenerationPolicy.outputLimit(maxOutputTokens,described.outputTokens)
        library = described.library
        if (live != null && key == described.key && seenTurns == described.turnCount && liveTools == wantsTools && liveOutputLimit == outputLimit && hasRoom(live)) return true
        closeLocked()
        liveTools = wantsTools
        conversation = engine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(described.preface),
                initialMessages = described.replay.flatMap { (user, model) -> listOf(Message.user(user), Message.model(model)) },
                tools = if (wantsTools) listOf(tool(searchTool)) else emptyList(),
                samplerConfig = SAMPLER,
                maxOutputToken = outputLimit,
                thinkingConfig = ThinkingConfig(enableThinking = false),
                prefillPrefaceOnInit = prefill,
            )
        )
        key = described.key
        seenTurns = described.turnCount
        liveOutputLimit = outputLimit
        return false
    }

    /** Il reste la place d'une réponse et d'un message de plus dans la fenêtre du fichier. */
    private fun hasRoom(live: Conversation): Boolean {
        val used = runCatching { live.getTokenCount() }.getOrDefault(Int.MAX_VALUE)
        return used + liveOutputLimit + TURN_RESERVE < maxNumTokens
    }

    /**
     * Envoie [message] et attend la fin de la réponse, en diffusant chaque fragment à [onChunk].
     *
     * Bloquant : à appeler depuis un fil de travail. La génération elle-même tourne sur le fil du
     * moteur natif ; l'attente est bornée par [timeoutMs], et au-delà la génération est
     * interrompue et la conversation abandonnée plutôt que réutilisée dans un état inconnu.
     */
    @OptIn(ExperimentalApi::class)
    fun send(described: ChatConversation, message: String, timeoutMs: Long, onChunk: (String) -> Unit, stop: NativeChatStop = NativeChatStop()): ChatReply {
        if (stop.requested) {
            invalidate()
            return ChatReply("", ChatStats(backend = backend), stopped = true)
        }
        val started = System.nanoTime()
        val timing = com.programmesport.AssistantStreamTiming { (System.nanoTime()-started)/1_000_000L }
        val live: Conversation
        val reused: Boolean
        synchronized(lock) {
            reused = ensure(described, prefill = false)
            live = checkNotNull(conversation)
        }
        var firstNs = 0L
        val stream = NativeChatStream(stop) { piece ->
            if (firstNs == 0L) firstNs = System.nanoTime()
            timing.accept(piece)
            onChunk(piece)
        }
        // Une conversation reprise a encore en mémoire ce que le modèle a écrit au tour précédent ;
        // si la personne a lu autre chose (phrase retirée, réponse remplacée), la note le lui dit.
        // Une conversation reconstruite rejoue déjà les réponses telles qu'affichées.
        val sent = if (reused) AssistantConversationPrompt.withCorrection(message, described.correction) else message
        synchronized(searches) { searches.clear() }
        active = live
        try {
            if (stop.requested) {
                synchronized(lock) { closeLocked() }
                return ChatReply("", ChatStats(backend = backend), stopped = true)
            }
            live.sendMessageAsync(sent, object : MessageCallback {
                override fun onMessage(message: Message) { stream.accept(message.toString()) }
                override fun onDone() { stream.complete() }
                override fun onError(throwable: Throwable) { stream.complete(throwable) }
            })
            stop.attach { live.cancelProcess() }
            if (!stream.await(timeoutMs)) {
                stream.closePublication()
                runCatching { live.cancelProcess() }
                // Existing NativeTaskWorker deadline returns TIMEOUT and quarantines this owner.
                // Do not close/release a conversation whose asynchronous native call is still live.
                stream.awaitQuiescence()
                synchronized(lock) { closeLocked() }
                throw LocalInferenceUnavailable(
                    AssistantFallbackReason.TIMEOUT,
                    "Le modèle local n'a pas terminé sa réponse en ${timeoutMs / 1000} s : génération interrompue.",
                )
            }
        } finally {
            stream.closePublication()
            stop.finish()
            active = null
        }
        stream.failure?.let {
            synchronized(lock) { closeLocked() }
            throw LocalInferenceUnavailable(
                AssistantFallbackReason.UNKNOWN,
                "Le moteur local a signalé une erreur pendant la génération : ${it.message ?: it.javaClass.simpleName}",
                it,
            )
        }
        val stopped = stream.stopped
        // Une génération interrompue laisse la conversation du moteur dans un état partiel
        // (b/450903294 : pas encore de retour arrière natif). Elle est donc reconstruite au tour
        // suivant, depuis l'historique que l'application conserve.
        synchronized(lock) { if (stopped) closeLocked() else seenTurns += 1 }
        val info = if (stopped) null else runCatching { live.getBenchmarkInfo() }.getOrNull()
        val context = if (stopped) 0 else runCatching { live.getTokenCount() }.getOrDefault(0)
        timing.finish()
        val totalMs = (System.nanoTime() - started) / 1_000_000L
        val decoded = info?.lastDecodeTokenCount ?: 0
        return ChatReply(
            text = stream.text(),
            stats = ChatStats(
                backend = backend,
                firstTokenMs = if (firstNs == 0L) 0 else (firstNs - started) / 1_000_000L,
                totalMs = totalMs,
                prefillTokens = info?.lastPrefillTokenCount ?: 0,
                prefillTokensPerSecond = info?.lastPrefillTokensPerSecond ?: 0.0,
                decodeTokens = decoded,
                decodeTokensPerSecond = info?.lastDecodeTokensPerSecond ?: 0.0,
                contextTokens = context,
                conversationReused = reused,
                hitOutputLimit = decoded >= com.programmesport.AssistantGenerationPolicy.outputLimit(maxOutputTokens,described.outputTokens) - 1,
                rawFirstSentenceMs = timing.firstSentenceMs,
            ),
            stopped = stopped,
            searches = synchronized(searches) { searches.toList() },
        )
    }

    /** Interrompt la génération en cours, s'il y en a une. Appelable depuis n'importe quel fil. */
    fun cancel() {
        active?.let { runCatching { it.cancelProcess() } }
    }

    /** Abandonne la conversation : la suivante sera reconstruite. */
    fun invalidate() = synchronized(lock) { closeLocked() }

    private fun closeLocked() {
        conversation?.let { runCatching { it.close() } }
        conversation = null
        key = null
        seenTurns = -1
    }

    override fun close() = invalidate()

    companion object {
        /** Marge gardée libre dans la fenêtre pour le prochain message et son bloc MOTEUR. */
        const val TURN_RESERVE = 400
        const val CANCEL_GRACE_MS = 3_000L

        /**
         * Échantillonnage sobre : un coach répond juste, il n'improvise pas. Graine fixe : la même
         * question sur le même profil rend la même réponse, ce qui rend la recette reproductible.
         */
        val SAMPLER = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.3, seed = 7)
    }
}
