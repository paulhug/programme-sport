package com.programmesport.adaptive

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** One request's voluntary Stop, remembered before native entry and never a Job cancellation. */
internal class NativeChatStop {
    private val gate = Any()
    @Volatile var requested: Boolean = false
        private set
    private var cancel: (() -> Unit)? = null
    private var issued = false
    private var finished = false
    @Volatile var cancellationFailure: Throwable? = null
        private set

    fun request() {
        val action = synchronized(gate) {
            if (finished) return
            requested = true
            cancellationLocked()
        }
        action?.let(::invokeCancellation)
    }

    /** Register only AFTER the async native generation has been started: early Stop cannot be lost. */
    fun attach(action: () -> Unit) {
        val pending = synchronized(gate) {
            if (finished) return
            cancel = action
            cancellationLocked()
        }
        pending?.let(::invokeCancellation)
    }

    private fun cancellationLocked(): (() -> Unit)? =
        if (requested && !issued && cancel != null) cancel.also { issued = true } else null

    private fun invokeCancellation(action: () -> Unit) {
        try { action() } catch (failure: Throwable) {
            synchronized(gate) { if (!finished) cancellationFailure = failure }
        }
    }

    fun finish() = synchronized(gate) { finished = true; cancel = null }
}

/** Callback publication and terminal acknowledgement share a gate. No JNI is closed by this class. */
internal class NativeChatStream(private val stop: NativeChatStop, private val onChunk: (String) -> Unit) {
    private val gate = Any()
    private val done = CountDownLatch(1)
    private val text = StringBuilder()
    private var publicationClosed = false
    private var terminal = false
    var failure: Throwable? = null
        private set
    var stopped = false
        private set

    fun accept(piece: String) = synchronized(gate) {
        if (publicationClosed || stop.requested || piece.isEmpty()) return
        text.append(piece)
        onChunk(piece)
    }

    fun complete(error: Throwable? = null) = synchronized(gate) {
        if (terminal) return
        terminal = true
        publicationClosed = true
        val terminalError = stop.cancellationFailure ?: error
        stopped = stop.requested && (terminalError == null || terminalError is java.util.concurrent.CancellationException)
        if (!stopped) failure = terminalError
        stop.finish()
        done.countDown()
    }

    fun closePublication() = synchronized(gate) { publicationClosed = true }
    fun text(): String = synchronized(gate) { text.toString() }
    fun await(timeoutMs: Long): Boolean = done.await(timeoutMs, TimeUnit.MILLISECONDS)

    /** The caller's existing timeout quarantines the owner; only a native terminal callback releases it. */
    fun awaitQuiescence() {
        var interrupted = false
        while (true) {
            try { done.await(); break } catch (_: InterruptedException) { interrupted = true }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }
}
