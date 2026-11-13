package com.programmesport.adaptive

import android.app.Service
import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import com.programmesport.Codec
import com.programmesport.InferenceBudget
import com.programmesport.InferenceBudgets
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/** Message protocol shared by [InferenceService] and [RemoteInferenceClient]. */
internal object InferenceProtocol {
    const val MSG_ERROR = 3
    /** Raw smoke test (see [NativeInferenceEngine.rawInfer]): always replies with MSG_RAW_RESULT,
     *  never MSG_ERROR — a failure is a value inside the carried metrics, not an IPC failure,
     *  because the whole point of this path is to observe the model directly, not to be routed
     *  through the same fallback plumbing it exists to audit. */
    const val MSG_RAW_INFER = 4
    const val MSG_RAW_RESULT = 5

    // Cycle 0.42 : conversation persistante, diffusée et interruptible.
    /** Ouvre le moteur et préremplit la préface pendant que la personne écrit. Répond MSG_PREPARED. */
    const val MSG_PREPARE = 6
    const val MSG_PREPARED = 7
    /** Un tour. Répond une suite de MSG_CHUNK puis MSG_CHAT_DONE, ou MSG_ERROR. */
    const val MSG_CHAT = 8
    const val MSG_CHUNK = 9
    const val MSG_CHAT_DONE = 10
    /** Arrête la génération en cours ; le tour se termine alors par MSG_CHAT_DONE « interrompu ». */
    const val MSG_CANCEL = 11
    /** La conversation du moteur sera reconstruite au prochain tour. */
    const val MSG_FORGET = 12
    /** Oublie les échecs GPU consignés sur cet appareil. */
    const val MSG_RESET_GPU = 13
    /** Timeout/lifecycle abandonment: cancel the owner and quarantine active JNI, never a voluntary result. */
    const val MSG_ABANDON = 14
    /** Intentional lifecycle/memory retirement: never start a fallback allocation. */
    const val MSG_RETIRED = 15
    const val KEY_REQUEST_ID = "request_id"
    const val KEY_SYSTEM = "system"
    const val KEY_ERROR = "error"
    const val KEY_PROMPT = "prompt"
    const val KEY_TIMEOUT_MS = "timeout_ms"
    const val KEY_BUDGET = "budget"
    const val KEY_METRICS = "metrics"
    /** Name of the AssistantFallbackReason that caused the failure, so the UI can report the
     *  real cause instead of a single opaque "modèle local indisponible". */
    const val KEY_REASON = "reason"
    const val KEY_CONVERSATION = "conversation"
    const val KEY_MESSAGE = "message"
    const val KEY_BACKEND = "backend"
    const val KEY_MAX_OUTPUT = "max_output"
    const val KEY_CHUNK = "chunk"
    const val KEY_REPLY = "reply"
    /** Le profil mémoire complet, en JSON, plafond du fichier compris. */
    const val KEY_BUDGET_JSON = "budget_json"
    const val KEY_MODEL_IDENTITY = "model_identity"
}

/**
 * Runs in its own process (see AndroidManifest `android:process=":inference"`). This is the
 * containment boundary for the local LLM: if the native LiteRT-LM library crashes or the OS
 * low-memory killer terminates this process, only this isolated process dies. The main UI
 * process observes it as an ordinary `onServiceDisconnected`, catchable like any other error,
 * instead of the whole application closing.
 */
class InferenceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val requests = ConcurrentHashMap<String, Job>()
    private val requestReplies = ConcurrentHashMap<String, Messenger>()
    private val chatStops = ConcurrentHashMap<String, NativeChatStop>()
    private fun launchRequest(id: String, replyTo: Messenger?, work: suspend () -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try { work() } finally {
                if (requests.remove(id, currentCoroutineContext().job)) requestReplies.remove(id)
            }
        }
        requests.put(id, job)?.cancel()
        if (replyTo != null) requestReplies[id] = replyTo
        job.start()
    }
    private val engine by lazy { NativeInferenceEngine(applicationContext) }
    private val nativeGate = Any()
    @Volatile private var nativeRequestId: String? = null

    private fun enterNative(requestId: String) = synchronized(nativeGate) { nativeRequestId = requestId }
    private fun leaveNative(requestId: String) = synchronized(nativeGate) {
        if (nativeRequestId == requestId) nativeRequestId = null
    }

    private val handler = Handler(Looper.getMainLooper()) { message ->
        if (message.what == InferenceProtocol.MSG_RAW_INFER) {
            val data = message.data
            val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID).orEmpty()
            val prompt = data?.getString(InferenceProtocol.KEY_PROMPT).orEmpty()
            val timeoutMs = data?.getLong(InferenceProtocol.KEY_TIMEOUT_MS) ?: 90_000L
            val budget = InferenceBudgets.byId(data?.getString(InferenceProtocol.KEY_BUDGET))
            // Vide sur un test « invite nue » : l'absence d'instructions est une mesure en soi.
            val system = data?.getString(InferenceProtocol.KEY_SYSTEM)?.takeIf { it.isNotBlank() }
            val preference = data?.getString(InferenceProtocol.KEY_BACKEND) ?: NativeInferenceEngine.BACKEND_AUTO
            val budgetJson = data?.getString(InferenceProtocol.KEY_BUDGET_JSON)
            val replyTo = message.replyTo
            launchRequest(requestId, replyTo) {
                val effective = budgetJson?.let { runCatching { Codec.json.decodeFromString<InferenceBudget>(it) }.getOrNull() } ?: budget
                val metrics = engine.rawInfer(prompt, timeoutMs, effective, system, preference)
                currentCoroutineContext().ensureActive()
                runCatching {
                    val reply = Message.obtain(null, InferenceProtocol.MSG_RAW_RESULT)
                    reply.setData(Bundle().apply {
                        putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                        putString(InferenceProtocol.KEY_METRICS, Codec.json.encodeToString(metrics))
                    })
                    replyTo?.send(reply)
                }
            }
            true
        } else if (message.what == InferenceProtocol.MSG_PREPARE) {
            val data = message.data
            val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID).orEmpty()
            val replyTo = message.replyTo
            launchRequest(requestId, replyTo) {
                try {
                    val conversation = Codec.json.decodeFromString<ChatConversationWire>(
                        data?.getString(InferenceProtocol.KEY_CONVERSATION).orEmpty()).toDomain()
                    val budget = Codec.json.decodeFromString<InferenceBudget>(data?.getString(InferenceProtocol.KEY_BUDGET_JSON).orEmpty())
                    val identity = Codec.json.decodeFromString<InferenceModelIdentity>(data?.getString(InferenceProtocol.KEY_MODEL_IDENTITY).orEmpty())
                    val backend = engine.prepare(conversation, budget,
                        data?.getString(InferenceProtocol.KEY_BACKEND) ?: NativeInferenceEngine.BACKEND_AUTO,
                        data?.getInt(InferenceProtocol.KEY_MAX_OUTPUT, 256) ?: 256, identity, { enterNative(requestId) })
                    reply(replyTo, InferenceProtocol.MSG_PREPARED, requestId) {
                        putString(InferenceProtocol.KEY_REPLY, Codec.json.encodeToString(PrepareWire(backend, engine.lastBackendNote, identity)))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (t: Throwable) {
                    replyError(replyTo, requestId, t)
                } finally {
                    leaveNative(requestId)
                }
            }
            true
        } else if (message.what == InferenceProtocol.MSG_CHAT) {
            val data = message.data
            val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID).orEmpty()
            val replyTo = message.replyTo
            val stop = NativeChatStop()
            chatStops.put(requestId, stop)?.finish()
            launchRequest(requestId, replyTo) {
                val owner = currentCoroutineContext().job
                try {
                    val conversation = Codec.json.decodeFromString<ChatConversationWire>(
                        data?.getString(InferenceProtocol.KEY_CONVERSATION).orEmpty()).toDomain()
                    val budget = Codec.json.decodeFromString<InferenceBudget>(data?.getString(InferenceProtocol.KEY_BUDGET_JSON).orEmpty())
                    val identity = Codec.json.decodeFromString<InferenceModelIdentity>(data?.getString(InferenceProtocol.KEY_MODEL_IDENTITY).orEmpty())
                    val chat = engine.chat(
                        conversation,
                        data?.getString(InferenceProtocol.KEY_MESSAGE).orEmpty(),
                        budget,
                        data?.getString(InferenceProtocol.KEY_BACKEND) ?: NativeInferenceEngine.BACKEND_AUTO,
                        data?.getInt(InferenceProtocol.KEY_MAX_OUTPUT, 256) ?: 256,
                        identity,
                        { enterNative(requestId) },
                        stop = stop,
                    ) { chunk ->
                        // Fil natif : Messenger.send est sûr depuis n'importe quel fil.
                        if (owner.isActive) reply(replyTo, InferenceProtocol.MSG_CHUNK, requestId) {
                            putString(InferenceProtocol.KEY_CHUNK, chunk)
                            putString(InferenceProtocol.KEY_MODEL_IDENTITY, Codec.json.encodeToString(identity))
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    reply(replyTo, InferenceProtocol.MSG_CHAT_DONE, requestId) {
                        putString(InferenceProtocol.KEY_REPLY, Codec.json.encodeToString(ChatReplyWire.of(chat, engine.lastBackendNote, identity)))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (t: Throwable) {
                    replyError(replyTo, requestId, t)
                } finally {
                    // The native worker may outlive this cancelled coroutine. Only its
                    // terminal path may finish the token and suppress a pending cancel.
                    chatStops.remove(requestId, stop)
                    leaveNative(requestId)
                }
            }
            true
        } else if (message.what == InferenceProtocol.MSG_CANCEL) {
            val requestId = message.data?.getString(InferenceProtocol.KEY_REQUEST_ID)
            val stop = requestId?.let(chatStops::get)
            if (stop != null) stop.request()
            else abandon(requestId) // preparation/raw work has no interrupted ChatReply contract
            true
        } else if (message.what == InferenceProtocol.MSG_ABANDON) {
            abandon(message.data?.getString(InferenceProtocol.KEY_REQUEST_ID))
            true
        } else if (message.what == InferenceProtocol.MSG_FORGET) {
            retireRequests()
            true
        } else if (message.what == InferenceProtocol.MSG_RESET_GPU) {
            engine.resetGpuVerdicts()
            true
        } else false
    }
    private fun abandon(requestId: String?) = synchronized(nativeGate) {
        val stop = requestId?.let(chatStops::get)
        if (stop != null) stop.abandon()
        else if (requestId != null && requestId == nativeRequestId) engine.cancel()
        if (requestId != null) requests[requestId]?.cancel()
    }

    /** Retire queued work as well as the current JNI owner. Cancelling only the engine would
     * let a coroutine waiting for its mutex load it again immediately after memory pressure. */
    private fun retireRequests() {
        val retired = requests.entries.map { Triple(it.key, it.value, requestReplies[it.key]) }
        engine.releaseEngine()
        retired.forEach { (id, job, target) ->
            chatStops[id]?.abandon()
            job.cancel()
            reply(target, InferenceProtocol.MSG_RETIRED, id) {}
        }
    }

    private fun reply(replyTo: Messenger?, what: Int, requestId: String, fill: Bundle.() -> Unit) {
        runCatching {
            val reply = Message.obtain(null, what)
            reply.setData(Bundle().apply {
                putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                fill()
            })
            replyTo?.send(reply)
        }
    }

    private fun replyError(replyTo: Messenger?, requestId: String, t: Throwable) {
        reply(replyTo, InferenceProtocol.MSG_ERROR, requestId) {
            putString(InferenceProtocol.KEY_ERROR, t.message ?: t.javaClass.simpleName)
            putString(
                InferenceProtocol.KEY_REASON,
                (t as? com.programmesport.LocalInferenceUnavailable)?.reason?.name
                    ?: com.programmesport.AssistantFallbackReason.ENGINE_START_FAILED.name,
            )
        }
    }

    private val messenger = Messenger(handler)

    override fun onBind(intent: Intent?): IBinder? = messenger.binder

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) retireRequests()
    }

    override fun onDestroy() {
        scope.cancel()
        engine.close()
        super.onDestroy()
    }
}
