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
import com.programmesport.InferenceBudgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/** Message protocol shared by [InferenceService] and [RemoteInferenceClient]. */
internal object InferenceProtocol {
    const val MSG_INTERPRET = 1
    const val MSG_RESULT = 2
    const val MSG_ERROR = 3
    /** Raw smoke test (see [NativeInferenceEngine.rawInfer]): always replies with MSG_RAW_RESULT,
     *  never MSG_ERROR — a failure is a value inside the carried metrics, not an IPC failure,
     *  because the whole point of this path is to observe the model directly, not to be routed
     *  through the same fallback plumbing it exists to audit. */
    const val MSG_RAW_INFER = 4
    const val MSG_RAW_RESULT = 5
    const val KEY_REQUEST_ID = "request_id"
    const val KEY_SYSTEM = "system"
    const val KEY_REQUEST = "request"
    const val KEY_TEXT = "text"
    const val KEY_ERROR = "error"
    const val KEY_PROMPT = "prompt"
    const val KEY_TIMEOUT_MS = "timeout_ms"
    const val KEY_BUDGET = "budget"
    const val KEY_METRICS = "metrics"
    /** Name of the AssistantFallbackReason that caused the failure, so the UI can report the
     *  real cause instead of a single opaque "modèle local indisponible". */
    const val KEY_REASON = "reason"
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
    private val engine by lazy { NativeInferenceEngine(applicationContext) }

    private val handler = Handler(Looper.getMainLooper()) { message ->
        if (message.what == InferenceProtocol.MSG_RAW_INFER) {
            val data = message.data
            val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID).orEmpty()
            val prompt = data?.getString(InferenceProtocol.KEY_PROMPT).orEmpty()
            val timeoutMs = data?.getLong(InferenceProtocol.KEY_TIMEOUT_MS) ?: 90_000L
            val budget = InferenceBudgets.byId(data?.getString(InferenceProtocol.KEY_BUDGET))
            // Vide sur un test « invite nue » : l'absence d'instructions est une mesure en soi.
            val system = data?.getString(InferenceProtocol.KEY_SYSTEM)?.takeIf { it.isNotBlank() }
            val replyTo = message.replyTo
            scope.launch {
                val metrics = engine.rawInfer(prompt, timeoutMs, budget, system)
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
        } else if (message.what == InferenceProtocol.MSG_INTERPRET) {
            val data = message.data
            val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID).orEmpty()
            val system = data?.getString(InferenceProtocol.KEY_SYSTEM).orEmpty()
            val request = data?.getString(InferenceProtocol.KEY_REQUEST).orEmpty()
            val budget = InferenceBudgets.byId(data?.getString(InferenceProtocol.KEY_BUDGET))
            val timeoutMs = data?.getLong(InferenceProtocol.KEY_TIMEOUT_MS)?.takeIf { it > 0 }
                ?: budget.turnTimeoutMs
            val replyTo = message.replyTo
            scope.launch {
                try {
                    val text = engine.interpret(system, request, budget, timeoutMs)
                    runCatching {
                        val reply = Message.obtain(null, InferenceProtocol.MSG_RESULT)
                        reply.setData(Bundle().apply {
                            putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                            putString(InferenceProtocol.KEY_TEXT, text)
                        })
                        replyTo?.send(reply)
                    }
                } catch (t: Throwable) {
                    runCatching {
                        val reply = Message.obtain(null, InferenceProtocol.MSG_ERROR)
                        reply.setData(Bundle().apply {
                            putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                            putString(InferenceProtocol.KEY_ERROR, t.message ?: t.javaClass.simpleName)
                            putString(
                                InferenceProtocol.KEY_REASON,
                                (t as? com.programmesport.LocalInferenceUnavailable)?.reason?.name
                                    ?: com.programmesport.AssistantFallbackReason.ENGINE_START_FAILED.name,
                            )
                        })
                        replyTo?.send(reply)
                    }
                }
            }
            true
        } else false
    }
    private val messenger = Messenger(handler)

    override fun onBind(intent: Intent?): IBinder? = messenger.binder

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) engine.releaseEngine()
    }

    override fun onDestroy() {
        engine.releaseEngine()
        scope.cancel()
        super.onDestroy()
    }
}
