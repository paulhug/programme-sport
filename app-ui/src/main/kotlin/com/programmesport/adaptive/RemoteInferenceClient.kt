package com.programmesport.adaptive

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.DeadObjectException
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import com.programmesport.AssistantFallbackReason
import com.programmesport.ChatConversation
import com.programmesport.Codec
import com.programmesport.InferenceBudget
import com.programmesport.InferenceBudgets
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Client side of the isolated inference process. Binding failures, a dead remote process or a
 * timeout all surface as a plain exception to the caller — never a crash of this (UI) process.
 * The existing deterministic fallback in `interpretAssistant` already treats any such exception
 * as "model unavailable" and answers without the LLM.
 */
internal class RemoteInferenceClient(private val context: Context, private val bindTimeoutMs: Long = 10_000L, private val unavailable: (AssistantFallbackReason) -> Unit = {}) {
    private val bindMutex = Mutex()
    @Volatile private var remote: Messenger? = null
    private val bindingGate = Any()
    private val bindingGeneration = java.util.concurrent.atomic.AtomicLong()
    private var binding: ServiceConnection? = null
    private var connecting: CompletableDeferred<Unit>? = null
    private val pendingRaw = ConcurrentHashMap<String, CompletableDeferred<String>>()

    /** Un tour en cours : où livrer les fragments, et la réponse finale. */
    private class PendingChat(val result: CompletableDeferred<String>, val onChunk: (String) -> Unit,
        val identity: InferenceModelIdentity?) {
        @Volatile var stopRequested = false
    }
    private val pendingChats = ConcurrentHashMap<String, PendingChat>()
    private val pendingPrepares = ConcurrentHashMap<String, CompletableDeferred<String>>()

    internal fun requestGeneration(): Long = synchronized(bindingGate) { bindingGeneration.get() }

    private val incomingHandler = Handler(Looper.getMainLooper()) { message ->
        val data = message.data
        val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID)
        when (message.what) {
            InferenceProtocol.MSG_CHUNK ->
                requestId?.let { pendingChats[it] }?.let { chat ->
                    val identity = data?.getString(InferenceProtocol.KEY_MODEL_IDENTITY)?.let {
                        runCatching { Codec.json.decodeFromString<InferenceModelIdentity>(it) }.getOrNull()
                    }
                    if (chat.identity != null && chat.identity != identity) {
                        pendingChats.remove(requestId, chat)
                        chat.result.completeExceptionally(LocalInferenceUnavailable(AssistantFallbackReason.MODEL_FILE_ALTERED,
                            "Identité de la réponse locale refusée."))
                        signal(InferenceProtocol.MSG_ABANDON, requestId)
                    } else if (!chat.stopRequested) data?.getString(InferenceProtocol.KEY_CHUNK)?.let { piece -> runCatching { chat.onChunk(piece) } }
                }
            InferenceProtocol.MSG_CHAT_DONE ->
                requestId?.let { pendingChats.remove(it) }?.result?.complete(data?.getString(InferenceProtocol.KEY_REPLY).orEmpty())
            InferenceProtocol.MSG_PREPARED ->
                requestId?.let { pendingPrepares.remove(it) }?.complete(data?.getString(InferenceProtocol.KEY_REPLY).orEmpty())
            InferenceProtocol.MSG_ERROR -> {
                val failure = LocalInferenceUnavailable(
                    data?.getString(InferenceProtocol.KEY_REASON)
                        ?.let { name -> AssistantFallbackReason.entries.firstOrNull { it.name == name } }
                        ?: AssistantFallbackReason.UNKNOWN,
                    data?.getString(InferenceProtocol.KEY_ERROR) ?: "Inférence locale indisponible.",
                )
                requestId?.let { pendingChats.remove(it) }?.result?.completeExceptionally(failure)
                requestId?.let { pendingPrepares.remove(it) }?.completeExceptionally(failure)
            }
            InferenceProtocol.MSG_RETIRED -> {
                val cancelled = CancellationException("Le moteur local a été libéré ; cette demande est annulée.")
                requestId?.let { pendingChats.remove(it) }?.result?.completeExceptionally(cancelled)
                requestId?.let { pendingPrepares.remove(it) }?.completeExceptionally(cancelled)
                requestId?.let { pendingRaw.remove(it) }?.completeExceptionally(cancelled)
            }
            InferenceProtocol.MSG_RAW_RESULT ->
                requestId?.let { pendingRaw.remove(it) }?.complete(data?.getString(InferenceProtocol.KEY_METRICS).orEmpty())
        }
        true
    }
    private val incomingMessenger = Messenger(incomingHandler)

    /** Set by the connection callbacks; read by [rawInfer] so a death becomes a report. */
    @Volatile private var lastProcessDeath: Long = 0L

    private fun failAllPending(cause: AssistantFallbackReason, reason: String, notifyUnavailable: Boolean = true,
                               recordProcessDeath: Boolean = cause == AssistantFallbackReason.ENGINE_PROCESS_LOST) {
        // Detach the failed generation before notifying the UI. That callback may immediately
        // start a fresh request; it must not be swept up as part of the old process death.
        val chats = pendingChats.values.toList(); pendingChats.clear()
        val prepares = pendingPrepares.values.toList(); pendingPrepares.clear()
        val raw = pendingRaw.values.toList(); pendingRaw.clear()
        if (notifyUnavailable) unavailable(cause)
        if (recordProcessDeath) lastProcessDeath = System.currentTimeMillis()
        chats.forEach { it.result.completeExceptionally(LocalInferenceUnavailable(cause, reason)) }
        prepares.forEach { it.completeExceptionally(LocalInferenceUnavailable(cause, reason)) }
        raw.forEach { it.completeExceptionally(LocalInferenceUnavailable(cause, reason)) }
    }

    /** Each attempt owns a distinct connection. Late callbacks from an abandoned attempt
     * cannot publish a messenger into a newer binding or complete its waiter. */
    private fun newConnection(waiter: CompletableDeferred<Unit>) = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) = synchronized(bindingGate) {
            if (binding !== this) return@synchronized
            if (binder == null) onNullBinding(name) else {
                remote = Messenger(binder)
                waiter.complete(Unit)
            }
        }
        private fun lost(reason: String) = synchronized(bindingGate) {
            if (binding !== this) return@synchronized
            bindingGeneration.incrementAndGet()
            waiter.completeExceptionally(LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST, reason))
            dropBinding(this)
            failAllPending(AssistantFallbackReason.ENGINE_PROCESS_LOST, reason)
        }
        override fun onServiceDisconnected(name: ComponentName?) = lost("Le moteur d'inférence local s'est arrêté (mémoire ou système). Nouvel essai possible.")
        override fun onBindingDied(name: ComponentName?) = lost("Liaison au moteur d'inférence local perdue. Nouvel essai possible.")
        override fun onNullBinding(name: ComponentName?) = synchronized(bindingGate) {
            if (binding !== this) return@synchronized
            waiter.completeExceptionally(LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Moteur d'inférence local indisponible."))
            dropBinding(this)
        }
    }

    private fun dropBinding(expected: ServiceConnection? = null) = synchronized(bindingGate) {
        val previous = binding
        if (expected != null && previous !== expected) return@synchronized
        binding = null
        remote = null
        connecting = null
        if (previous != null) runCatching { context.unbindService(previous) }
    }

    private fun requireGeneration(expected: Long) {
        if (bindingGeneration.get() != expected) throw LocalInferenceUnavailable(
            AssistantFallbackReason.ENGINE_PROCESS_LOST, "La demande a été interrompue lors de la libération du moteur local.",
        )
    }

    private suspend fun ensureBound(generation: Long) {
        synchronized(bindingGate) { requireGeneration(generation); if (remote != null) return }
        bindMutex.withLock {
            synchronized(bindingGate) { requireGeneration(generation); if (remote != null) return }
            val waiter = CompletableDeferred<Unit>()
            val attempt = newConnection(waiter)
            val started = withContext(Dispatchers.Main.immediate) {
                synchronized(bindingGate) {
                    requireGeneration(generation)
                    dropBinding()
                    binding = attempt
                    connecting = waiter
                    // Keep the native process at the foreground client's importance.
                    runCatching { context.bindService(Intent(context, InferenceService::class.java), attempt,
                        Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT) }.getOrDefault(false)
                }
            }
            try {
                if (!started) throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED,
                    "Impossible de démarrer le moteur d'inférence local.")
                withTimeout(bindTimeoutMs) { waiter.await() }
            } catch (failure: Throwable) {
                withContext(NonCancellable + Dispatchers.Main.immediate) { dropBinding(attempt) }
                throw failure
            } finally {
                synchronized(bindingGate) { if (connecting === waiter) connecting = null }
            }
        }
    }

    private fun messengerFor(generation: Long): Messenger = synchronized(bindingGate) {
        requireGeneration(generation)
        remote ?: throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Moteur d'inférence local indisponible.")
    }

    /** A failed Binder send can precede Android's disconnection callback. Retire only its owner. */
    private fun sendFailed(generation: Long, messenger: Messenger, failure: RemoteException): LocalInferenceUnavailable {
        val unavailable = LocalInferenceUnavailable(
            AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local indisponible.", failure,
        )
        // A too-large transaction is not proof that the service or its other requests died.
        if (failure is DeadObjectException) synchronized(bindingGate) {
            if (bindingGeneration.get() == generation && remote === messenger) {
                bindingGeneration.incrementAndGet()
                connecting?.completeExceptionally(unavailable)
                dropBinding()
                // DeadObjectException may also signal a low-level Binder error. Reset the
                // connection, but leave claims of actual process death to Android's evidence.
                failAllPending(AssistantFallbackReason.ENGINE_PROCESS_LOST, "Liaison au moteur local perdue. Nouvel essai possible.",
                    recordProcessDeath = false)
            }
        }
        return unavailable
    }

    private suspend fun send(what: Int, generation: Long, fill: Bundle.() -> Unit) {
        ensureBound(generation)
        val messenger = messengerFor(generation)
        val message = Message.obtain(null, what).apply { replyTo = incomingMessenger }
        message.setData(Bundle().apply(fill))
        try {
            synchronized(bindingGate) {
                requireGeneration(generation)
                if (remote !== messenger) throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST,
                    "Liaison locale remplacée avant l'envoi.")
                messenger.send(message)
            }
        } catch (e: RemoteException) {
            throw sendFailed(generation, messenger, e)
        }
    }

    /** Envoi sans réponse attendue (interrompre, oublier) : sans effet si le processus n'est pas lié. */
    private fun signal(what: Int, requestId: String? = null) {
        val (generation, messenger) = synchronized(bindingGate) {
            bindingGeneration.get() to (remote ?: return)
        }
        runCatching { synchronized(bindingGate) {
            if (bindingGeneration.get() == generation && remote === messenger) messenger.send(Message.obtain(null, what).apply {
                if (requestId != null) data = Bundle().apply { putString(InferenceProtocol.KEY_REQUEST_ID, requestId) }
            })
        } }.onFailure { if (it is RemoteException) sendFailed(generation, messenger, it) }
    }

    /**
     * Un tour de conversation. [onChunk] est appelé sur le fil principal à chaque fragment. Le
     * délai est celui du profil plus une marge : le processus d'inférence applique le sien, ceci
     * ne protège que d'un processus muet.
     */
    suspend fun chat(
        conversation: ChatConversation,
        message: String,
        budget: InferenceBudget,
        backendPreference: String,
        maxOutput: Int,
        identity: InferenceModelIdentity? = null,
        expectedGeneration: Long? = null,
        onChunk: (String) -> Unit,
    ): ChatReplyWire {
        val requestId = UUID.randomUUID().toString()
        val result = CompletableDeferred<String>()
        val pending = PendingChat(result, onChunk, identity)
        val generation = synchronized(bindingGate) {
            expectedGeneration?.let(::requireGeneration)
            pendingChats[requestId] = pending
            bindingGeneration.get()
        }
        try {
            send(InferenceProtocol.MSG_CHAT, generation) {
                putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                putString(InferenceProtocol.KEY_CONVERSATION, Codec.json.encodeToString(ChatConversationWire.of(conversation)))
                putString(InferenceProtocol.KEY_MESSAGE, message)
                putString(InferenceProtocol.KEY_BUDGET_JSON, Codec.json.encodeToString(budget))
                putString(InferenceProtocol.KEY_BACKEND, backendPreference)
                putInt(InferenceProtocol.KEY_MAX_OUTPUT, chatOutputLimit(conversation, budget, maxOutput))
                identity?.let { putString(InferenceProtocol.KEY_MODEL_IDENTITY, Codec.json.encodeToString(it)) }
            }
            if (pending.stopRequested) signal(InferenceProtocol.MSG_CANCEL, requestId)
            val json = withTimeout(InferenceBudgets.requestTimeoutMs(budget)) { result.await() }
            return Codec.json.decodeFromString<ChatReplyWire>(json).also {
                identity?.let { expected -> requireInferenceIdentity(expected, it.modelIdentity) }
            }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            // Délai dépassé ou attente abandonnée : la génération native ne doit pas continuer
            // pour une réponse que plus personne n'attend.
            signal(InferenceProtocol.MSG_ABANDON, requestId)
            throw e
        } finally {
            pendingChats.remove(requestId)
        }
    }

    /** Ouvre le moteur et préremplit la préface. Rend le processeur retenu et sa raison. */
    suspend fun prepare(
        conversation: ChatConversation,
        budget: InferenceBudget,
        backendPreference: String,
        maxOutput: Int,
        identity: InferenceModelIdentity? = null,
        expectedGeneration: Long? = null,
    ): PrepareWire {
        val requestId = UUID.randomUUID().toString()
        val result = CompletableDeferred<String>()
        val generation = synchronized(bindingGate) {
            expectedGeneration?.let(::requireGeneration)
            pendingPrepares[requestId] = result
            bindingGeneration.get()
        }
        try {
            send(InferenceProtocol.MSG_PREPARE, generation) {
                putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                putString(InferenceProtocol.KEY_CONVERSATION, Codec.json.encodeToString(ChatConversationWire.of(conversation)))
                putString(InferenceProtocol.KEY_BUDGET_JSON, Codec.json.encodeToString(budget))
                putString(InferenceProtocol.KEY_BACKEND, backendPreference)
                putInt(InferenceProtocol.KEY_MAX_OUTPUT, chatOutputLimit(conversation, budget, maxOutput))
                identity?.let { putString(InferenceProtocol.KEY_MODEL_IDENTITY, Codec.json.encodeToString(it)) }
            }
            val json = withTimeout(InferenceBudgets.requestTimeoutMs(budget)) { result.await() }
            return Codec.json.decodeFromString<PrepareWire>(json).also {
                identity?.let { expected -> requireInferenceIdentity(expected, it.modelIdentity) }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            signal(InferenceProtocol.MSG_ABANDON, requestId)
            throw cancelled
        } finally {
            pendingPrepares.remove(requestId)
        }
    }

    /** Arrête la génération en cours : le tour se termine par une réponse marquée interrompue. */
    fun cancelChat() {
        pendingChats.entries.toList().forEach { (id, pending) ->
            pending.stopRequested = true
            signal(InferenceProtocol.MSG_CANCEL, id)
        }
    }

    /** La conversation du moteur sera reconstruite au prochain tour. */
    fun forget() = signal(InferenceProtocol.MSG_FORGET)

    /** Oublie les échecs GPU consignés : le prochain démarrage réessaiera. */
    fun resetGpu() = signal(InferenceProtocol.MSG_RESET_GPU)

    /**
     * Raw smoke test. Unlike [chat], a failure of the model is data, not an exception.
     *
     * Until this cycle that held only on the service side: when the `:inference` process *died*,
     * this method threw and the smoke-test screen showed a bare error — so the single most
     * informative case produced no measurements at all
     * (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut F). A death now produces a full report
     * carrying Android's own post-mortem, which is what tells "killed by the system" apart from
     * "crashed natively".
     */
    suspend fun rawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String? = null,
        backendPreference: String = NativeInferenceEngine.BACKEND_AUTO,
        expectedGeneration: Long? = null,
    ): RawInferenceMetrics {
        val startedAt = System.currentTimeMillis()
        return try {
            requestRawInfer(prompt, timeoutMs, budget, system, backendPreference, expectedGeneration)
        } catch (t: kotlinx.coroutines.TimeoutCancellationException) {
            // Notre propre budget a expiré : c'est un résultat, pas une annulation. Le confondre
            // avec la cancellation ci-dessous ramènerait le cas le plus fréquent à un message
            // d'erreur nu, ce que ce cycle corrige précisément.
            deathReport(prompt, timeoutMs, budget, startedAt, t)
        } catch (t: kotlinx.coroutines.CancellationException) {
            // Annulation venue de l'extérieur (écran quitté, portée annulée) : la laisser
            // remonter, l'avaler casserait la concurrence structurée.
            throw t
        } catch (t: Throwable) {
            deathReport(prompt, timeoutMs, budget, startedAt, t)
        }
    }

    private suspend fun requestRawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String?,
        backendPreference: String,
        expectedGeneration: Long?,
    ): RawInferenceMetrics {
        val generation = synchronized(bindingGate) {
            expectedGeneration?.let(::requireGeneration)
            bindingGeneration.get()
        }
        ensureBound(generation)
        val messenger = messengerFor(generation)
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        synchronized(bindingGate) { requireGeneration(generation); pendingRaw[requestId] = deferred }
        val message = Message.obtain(null, InferenceProtocol.MSG_RAW_INFER).apply {
            replyTo = incomingMessenger
        }
        message.setData(Bundle().apply {
            putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
            putString(InferenceProtocol.KEY_PROMPT, prompt)
            putLong(InferenceProtocol.KEY_TIMEOUT_MS, timeoutMs)
            putString(InferenceProtocol.KEY_BUDGET, budget.id)
            putString(InferenceProtocol.KEY_BUDGET_JSON, Codec.json.encodeToString(budget))
            putString(InferenceProtocol.KEY_BACKEND, backendPreference)
            putString(InferenceProtocol.KEY_SYSTEM, system.orEmpty())
        })
        try {
            synchronized(bindingGate) { requireGeneration(generation); messenger.send(message) }
        } catch (e: RemoteException) {
            pendingRaw.remove(requestId)
            throw sendFailed(generation, messenger, e)
        }
        val json = try {
            withTimeout(timeoutMs + 15_000L) { deferred.await() }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            signal(InferenceProtocol.MSG_ABANDON, requestId)
            throw cancelled
        } finally {
            pendingRaw.remove(requestId)
        }
        // `logTail()` lance `logcat` et `exits()` interroge ActivityManager : deux opérations
        // d'entrée-sortie. Cette fonction est appelée depuis un `rememberCoroutineScope()`,
        // donc sur le thread principal — les y laisser produirait des à-coups, voire un ANR
        // sur un appareil lent, précisément pendant qu'on diagnostique la lenteur.
        val forensics = withContext(Dispatchers.IO) {
            InferenceProcessForensics.exits(context) to InferenceProcessForensics.logTail()
        }
        return Codec.json.decodeFromString<RawInferenceMetrics>(json).copy(
            processExits = forensics.first,
            nativeLogTail = forensics.second,
        )
    }

    /**
     * The report for a run the inference process did not survive. Every figure that can still be
     * read from *this* process is filled in; the rest stays at its default rather than being
     * invented, and the verdict is computed from what Android says about the death.
     */
    private suspend fun deathReport(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        startedAt: Long,
        cause: Throwable,
    ): RawInferenceMetrics {
        // Même raison que ci-dessus : autopsie, journaux et taille de fichier sont des
        // entrées-sorties, et cet appel vient du thread principal.
        val (exits, logTail) = withContext(Dispatchers.IO) {
            InferenceProcessForensics.exits(context, since = startedAt - 5_000L) to
                InferenceProcessForensics.logTail()
        }
        val died = exits.isNotEmpty() || lastProcessDeath >= startedAt
        val selected = assistantSelectedCard(context)
        val modelFile = assistantInstalledModel(context)?.file
        val system = InferenceProcessProbes.systemMemory(context)
        return RawInferenceMetrics(
            prompt = prompt,
            modelId = selected.id,
            modelTitle = selected.title,
            engineWasAlreadyWarm = false,
            loadDurationMs = 0,
            generationDurationMs = 0,
            totalDurationMs = System.currentTimeMillis() - startedAt,
            timeoutBudgetMs = timeoutMs,
            timedOut = cause is kotlinx.coroutines.TimeoutCancellationException,
            terminationReason = if (died || cause !is kotlinx.coroutines.TimeoutCancellationException) "ERROR" else "TIMEOUT",
            errorClass = cause.javaClass.name,
            errorMessage = cause.message ?: cause.javaClass.simpleName,
            processDied = died,
            processExits = exits,
            modelPath = modelFile?.absolutePath,
            modelSizeBytes = runCatching { modelFile?.length() ?: 0L }.getOrDefault(0L),
            engineConfigSummary = "profil ${budget.title} · maxNumTokens ${budget.maxNumTokens} · " +
                "maxOutputToken ${budget.maxOutputToken}",
            systemCharacters = 0,
            promptCharacters = prompt.length,
            contextWindowTokens = budget.maxNumTokens,
            outputBudgetTokens = budget.maxOutputToken,
            systemAvailableRamAfterBytes = system?.availMem ?: 0L,
            systemTotalRamBytes = system?.totalMem ?: 0L,
            systemLowMemoryThresholdBytes = system?.threshold ?: 0L,
            systemLowMemory = system?.lowMemory ?: false,
            nativeLogTail = logTail,
        )
    }

    /** Called on memory pressure and on ViewModel clear: frees the whole isolated process. */
    fun release() {
        synchronized(bindingGate) {
            bindingGeneration.incrementAndGet()
            connecting?.completeExceptionally(LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_PROCESS_LOST,
                "Moteur d'inférence local libéré."))
            dropBinding()
            failAllPending(AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local libéré.",
                notifyUnavailable = false, recordProcessDeath = false)
        }
    }
}
