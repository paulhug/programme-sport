package com.programmesport.adaptive

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import com.programmesport.AssistantFallbackReason
import com.programmesport.Codec
import com.programmesport.InferenceBudget
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString

/**
 * Client side of the isolated inference process. Binding failures, a dead remote process or a
 * timeout all surface as a plain exception to the caller — never a crash of this (UI) process.
 * The existing deterministic fallback in `interpretAssistant` already treats any such exception
 * as "model unavailable" and answers without the LLM.
 */
internal class RemoteInferenceClient(private val context: Context) {
    private val bindMutex = Mutex()
    private var remote: Messenger? = null
    private var connecting: CompletableDeferred<Unit>? = null
    private val pending = ConcurrentHashMap<String, CompletableDeferred<String>>()
    private val pendingRaw = ConcurrentHashMap<String, CompletableDeferred<String>>()

    private val incomingHandler = Handler(Looper.getMainLooper()) { message ->
        val data = message.data
        val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID)
        when (message.what) {
            InferenceProtocol.MSG_RESULT ->
                requestId?.let { pending.remove(it) }?.complete(data?.getString(InferenceProtocol.KEY_TEXT).orEmpty())
            InferenceProtocol.MSG_ERROR ->
                requestId?.let { pending.remove(it) }?.completeExceptionally(
                    LocalInferenceUnavailable(
                        data?.getString(InferenceProtocol.KEY_REASON)
                            ?.let { name -> AssistantFallbackReason.entries.firstOrNull { it.name == name } }
                            ?: AssistantFallbackReason.UNKNOWN,
                        data?.getString(InferenceProtocol.KEY_ERROR) ?: "Inférence locale indisponible.",
                    )
                )
            InferenceProtocol.MSG_RAW_RESULT ->
                requestId?.let { pendingRaw.remove(it) }?.complete(data?.getString(InferenceProtocol.KEY_METRICS).orEmpty())
        }
        true
    }
    private val incomingMessenger = Messenger(incomingHandler)

    /** Set by the connection callbacks; read by [rawInfer] so a death becomes a report. */
    @Volatile private var lastProcessDeath: Long = 0L

    private fun failAllPending(cause: AssistantFallbackReason, reason: String) {
        if (cause == AssistantFallbackReason.ENGINE_PROCESS_LOST) lastProcessDeath = System.currentTimeMillis()
        val keys = pending.keys.toList()
        keys.forEach { key -> pending.remove(key)?.completeExceptionally(LocalInferenceUnavailable(cause, reason)) }
        val rawKeys = pendingRaw.keys.toList()
        rawKeys.forEach { key -> pendingRaw.remove(key)?.completeExceptionally(LocalInferenceUnavailable(cause, reason)) }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            remote = binder?.let { Messenger(it) }
            connecting?.complete(Unit)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null
            failAllPending(
                AssistantFallbackReason.ENGINE_PROCESS_LOST,
                "Le moteur d'inférence local s'est arrêté (mémoire ou système). Nouvel essai possible.",
            )
        }

        override fun onBindingDied(name: ComponentName?) {
            remote = null
            failAllPending(
                AssistantFallbackReason.ENGINE_PROCESS_LOST,
                "Liaison au moteur d'inférence local perdue. Nouvel essai possible.",
            )
        }

        override fun onNullBinding(name: ComponentName?) {
            connecting?.completeExceptionally(
                LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Moteur d'inférence local indisponible.")
            )
        }
    }

    private suspend fun ensureBound() {
        if (remote != null) return
        bindMutex.withLock {
            if (remote != null) return
            val deferred = CompletableDeferred<Unit>()
            connecting = deferred
            val started = runCatching {
                // BIND_AUTO_CREATE alone leaves the inference process classified as an ordinary
                // *service* while the activity using it is in the foreground. That process holds
                // the largest allocation on the device (the mmap'd weights), which makes it the
                // low-memory killer's first pick — the best-supported explanation for the
                // "moteur interrompu" reported at every recette since 0.34
                // (docs/DIAGNOSTIC-RUNTIME-IA-0.37.md, défaut A). BIND_IMPORTANT raises it to
                // the client's own importance, which is exactly what this flag is for.
                context.bindService(
                    Intent(context, InferenceService::class.java),
                    connection,
                    Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT,
                )
            }.getOrDefault(false)
            if (!started) {
                connecting = null
                throw LocalInferenceUnavailable(
                    AssistantFallbackReason.ENGINE_START_FAILED, "Impossible de démarrer le moteur d'inférence local.",
                )
            }
            try {
                withTimeout(10_000L) { deferred.await() }
            } finally {
                connecting = null
            }
        }
    }

    suspend fun interpret(system: String, request: String, budget: InferenceBudget): String {
        ensureBound()
        val messenger = remote ?: throw LocalInferenceUnavailable(
            AssistantFallbackReason.ENGINE_START_FAILED, "Moteur d'inférence local indisponible.",
        )
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pending[requestId] = deferred
        val message = Message.obtain(null, InferenceProtocol.MSG_INTERPRET).apply {
            replyTo = incomingMessenger
        }
        message.setData(Bundle().apply {
            putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
            putString(InferenceProtocol.KEY_SYSTEM, system)
            putString(InferenceProtocol.KEY_REQUEST, request)
            putString(InferenceProtocol.KEY_BUDGET, budget.id)
            putLong(InferenceProtocol.KEY_TIMEOUT_MS, budget.turnTimeoutMs)
        })
        try {
            messenger.send(message)
        } catch (e: RemoteException) {
            pending.remove(requestId)
            throw LocalInferenceUnavailable(
                AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local indisponible.", e,
            )
        }
        return try {
            deferred.await()
        } finally {
            pending.remove(requestId)
        }
    }

    /**
     * Raw smoke test. Unlike [interpret], a failure of the model is data, not an exception.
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
    ): RawInferenceMetrics {
        val startedAt = System.currentTimeMillis()
        return try {
            requestRawInfer(prompt, timeoutMs, budget, system)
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
        system: String? = null,
    ): RawInferenceMetrics {
        ensureBound()
        val messenger = remote ?: throw LocalInferenceUnavailable(
            AssistantFallbackReason.ENGINE_START_FAILED, "Moteur d'inférence local indisponible.",
        )
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pendingRaw[requestId] = deferred
        val message = Message.obtain(null, InferenceProtocol.MSG_RAW_INFER).apply {
            replyTo = incomingMessenger
        }
        message.setData(Bundle().apply {
            putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
            putString(InferenceProtocol.KEY_PROMPT, prompt)
            putLong(InferenceProtocol.KEY_TIMEOUT_MS, timeoutMs)
            putString(InferenceProtocol.KEY_BUDGET, budget.id)
            putString(InferenceProtocol.KEY_SYSTEM, system.orEmpty())
        })
        try {
            messenger.send(message)
        } catch (e: RemoteException) {
            pendingRaw.remove(requestId)
            throw LocalInferenceUnavailable(
                AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local indisponible.", e,
            )
        }
        val json = try {
            withTimeout(timeoutMs + 15_000L) { deferred.await() }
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
            terminationReason = if (died) "ERROR" else "TIMEOUT",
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
        runCatching { context.unbindService(connection) }
        remote = null
        failAllPending(AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local libéré.")
    }
}
