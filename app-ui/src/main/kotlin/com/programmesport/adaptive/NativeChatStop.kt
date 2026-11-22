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
    private var cancellationRequested = false
    private var cancellationReturned = CountDownLatch(0)
    private var finished = false
    @Volatile var cancellationFailure: Throwable? = null
        private set

    fun request() {
        val action = synchronized(gate) {
            if (finished) return
            requested = true
            cancellationRequested = true
            cancellationLocked()
        }
        action?.let(::invokeCancellation)
    }

    /** Lifecycle/deadline cancellation uses the same native owner without claiming voluntary Stop. */
    fun abandon() {
        val action = synchronized(gate) {
            if (finished) return
            cancellationRequested = true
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
        if (cancellationRequested && !issued && cancel != null) cancel.also {
            issued = true
            // Reserve ownership before releasing the gate, including selection-to-invocation.
            cancellationReturned = CountDownLatch(1)
        } else null

    private fun invokeCancellation(action: () -> Unit) {
        try { action() } catch (failure: Throwable) {
            cancellationFailure = failure
        } finally {
            cancellationReturned.countDown()
        }
    }

    fun finish() = synchronized(gate) { finished = true; cancel = null }

    /** Called only by the worker after terminal acknowledgement, never from the native callback. */
    fun awaitCancellation(timeoutNanos: Long): Boolean =
        synchronized(gate) { cancellationReturned }.await(timeoutNanos.coerceAtLeast(0), TimeUnit.NANOSECONDS)

    fun awaitCancellation() = synchronized(gate) { cancellationReturned }.await()
}

/** Callback publication and terminal acknowledgement share a gate. No JNI is closed by this class. */
internal class NativeChatStream(private val stop: NativeChatStop, private val onChunk: (String) -> Unit) {
    private val gate = Any()
    private val done = CountDownLatch(1)
    private val text = StringBuilder()
    private var publicationClosed = false
    private var terminal = false
    private var terminalError: Throwable? = null
    val failure: Throwable?
        get() = synchronized(gate) { (stop.cancellationFailure ?: terminalError).takeUnless { stopped } }
    val stopped: Boolean
        get() = synchronized(gate) {
            val error = stop.cancellationFailure ?: terminalError
            terminal && stop.requested && (error == null || error is java.util.concurrent.CancellationException)
        }

    fun accept(piece: String): Unit = synchronized(gate) {
        if (publicationClosed || stop.requested || piece.isEmpty()) return
        text.append(piece)
        onChunk(piece)
    }

    fun complete(error: Throwable? = null): Unit = synchronized(gate) {
        if (terminal) return
        terminal = true
        publicationClosed = true
        terminalError = error
        stop.finish()
        done.countDown()
    }

    fun closePublication() = synchronized(gate) { publicationClosed = true }
    fun text(): String = synchronized(gate) { text.toString() }
    fun await(timeoutMs: Long): Boolean {
        val started = System.nanoTime()
        if (!done.await(timeoutMs, TimeUnit.MILLISECONDS)) return false
        return stop.awaitCancellation(TimeUnit.MILLISECONDS.toNanos(timeoutMs) - (System.nanoTime() - started))
    }

    /** The caller's deadline quarantines the owner until generation and concurrent cancellation return. */
    fun awaitQuiescence() {
        var interrupted = false
        while (true) {
            try { done.await(); stop.awaitCancellation(); break } catch (_: InterruptedException) { interrupted = true }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }
}
