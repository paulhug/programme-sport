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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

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

    private val incomingHandler = Handler(Looper.getMainLooper()) { message ->
        val data = message.data
        val requestId = data?.getString(InferenceProtocol.KEY_REQUEST_ID)
        val deferred = requestId?.let { pending.remove(it) }
        when (message.what) {
            InferenceProtocol.MSG_RESULT ->
                deferred?.complete(data?.getString(InferenceProtocol.KEY_TEXT).orEmpty())
            InferenceProtocol.MSG_ERROR ->
                deferred?.completeExceptionally(
                    RuntimeException(data?.getString(InferenceProtocol.KEY_ERROR) ?: "Inférence locale indisponible.")
                )
        }
        true
    }
    private val incomingMessenger = Messenger(incomingHandler)

    private fun failAllPending(reason: String) {
        val keys = pending.keys.toList()
        keys.forEach { key -> pending.remove(key)?.completeExceptionally(RuntimeException(reason)) }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            remote = binder?.let { Messenger(it) }
            connecting?.complete(Unit)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null
            failAllPending("Le moteur d'inférence local s'est arrêté (mémoire ou système). Nouvel essai possible.")
        }

        override fun onBindingDied(name: ComponentName?) {
            remote = null
            failAllPending("Liaison au moteur d'inférence local perdue. Nouvel essai possible.")
        }

        override fun onNullBinding(name: ComponentName?) {
            connecting?.completeExceptionally(RuntimeException("Moteur d'inférence local indisponible."))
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
                error("Impossible de démarrer le moteur d'inférence local.")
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
        val messenger = remote ?: error("Moteur d'inférence local indisponible.")
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pending[requestId] = deferred
        val message = Message.obtain(null, InferenceProtocol.MSG_INTERPRET).apply {
            replyTo = incomingMessenger
            data = Bundle().apply {
                putString(InferenceProtocol.KEY_REQUEST_ID, requestId)
                putString(InferenceProtocol.KEY_SYSTEM, system)
                putString(InferenceProtocol.KEY_REQUEST, request)
            }
        }
        try {
            messenger.send(message)
        } catch (e: RemoteException) {
            pending.remove(requestId)
            error("Moteur d'inférence local indisponible.")
        }
        return try {
            deferred.await()
        } finally {
            pending.remove(requestId)
        }
    }

    /** Called on memory pressure and on ViewModel clear: frees the whole isolated process. */
    fun release() {
        runCatching { context.unbindService(connection) }
        remote = null
        failAllPending("Moteur d'inférence local libéré.")
    }
}
