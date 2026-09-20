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
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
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

    private fun failAllPending(cause: AssistantFallbackReason, reason: String) {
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
                context.bindService(Intent(context, InferenceService::class.java), connection, Context.BIND_AUTO_CREATE)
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

    suspend fun interpret(system: String, request: String): String {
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

    /** See [NativeInferenceEngine.rawInfer]: unlike [interpret], this never throws for a model
     *  failure — timeout, crash or refusal all come back as data inside [RawInferenceMetrics].
     *  It can still throw for a genuine IPC failure (process never replied at all), which the
     *  smoke test UI reports as a distinct, honest outcome rather than folding it into the
     *  model's own metrics. */
    suspend fun rawInfer(prompt: String, timeoutMs: Long): RawInferenceMetrics {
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
        return Codec.json.decodeFromString(json)
    }

    /** Called on memory pressure and on ViewModel clear: frees the whole isolated process. */
    fun release() {
        runCatching { context.unbindService(connection) }
        remote = null
        failAllPending(AssistantFallbackReason.ENGINE_PROCESS_LOST, "Moteur d'inférence local libéré.")
    }
}
