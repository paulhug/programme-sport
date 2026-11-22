package com.programmesport.adaptive

import com.programmesport.AssistantFallbackReason
import com.programmesport.LocalInferenceUnavailable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** One native allocation owner for the entire engine lifetime. Cancelling an await cannot
 * cancel JNI: quarantine that owner until its call returns and its resources are closed.
 * No replacement thread, overlapping load, interrupt-based recovery or caller-thread close. */
internal class NativeTaskWorker(
    private val cleanup: () -> Unit,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "inference-native").apply { isDaemon = true }
    },
) {
    private class Call { var abandoned = false }
    private val gate = Any()
    private var active: Call? = null
    private var latest: Call? = null
    private var releases = 0
    private var closed = false

    suspend fun <T> run(budgetMs: Long, block: () -> T): T? {
        val call = Call()
        val deferred = CompletableDeferred<Result<T>>()
        synchronized(gate) {
            if (closed) throw LocalInferenceUnavailable(
                AssistantFallbackReason.ENGINE_START_FAILED,
                "Le moteur local a été arrêté.",
            )
            if (active != null || releases > 0) throw LocalInferenceUnavailable(
                AssistantFallbackReason.TIMEOUT,
                "Le chargement ou la réponse précédente occupe encore le moteur. Attendez la fin de cet appel, puis réessayez.",
            )
            val previousLatest=latest
            active = call
            latest = call
            try {
                executor.execute {
                    val outcome = runCatching(block)
                    val discard = synchronized(gate) {
                        if (!call.abandoned) {
                            active = null
                            deferred.complete(outcome)
                            false
                        } else true
                    }
                    if (discard) {
                        // Never hold the gate across JNI close: lifecycle callbacks must return
                        // promptly even when native disposal itself is slow.
                        runCatching(cleanup)
                        synchronized(gate) {
                            active = null
                            deferred.complete(Result.failure(LocalInferenceUnavailable(
                                AssistantFallbackReason.ENGINE_START_FAILED,
                                "Le moteur a été libéré pendant cet appel ; son résultat n'est plus utilisable.",
                            )))
                        }
                    }
                }
            } catch (failure: Throwable) {
                active = null
                latest = previousLatest
                throw failure
            }
        }
        fun abandon() = synchronized(gate) {
            if (active === call) call.abandoned = true
            else if(latest === call) release() // Completion raced cancellation of this owner only.
            // A later accepted native call owns the conversation now. An old continuation
            // must not abandon that call or close its engine after its own result completed.
        }
        return try {
            val result = withTimeoutOrNull(budgetMs) { deferred.await() }
            if (result == null) { abandon(); null } else result.getOrThrow()
        } catch (cancelled: CancellationException) {
            abandon()
            throw cancelled
        }
    }

    /** Called by lifecycle/memory callbacks. Queues close on the existing owner, never JNI on
     * Android's main thread. Also invalidates an in-progress result before its publication. */
    fun release() = synchronized(gate) {
        if (closed) return@synchronized
        active?.let { it.abandoned = true; return@synchronized }
        if (releases != 0) return@synchronized
        releases++
        executor.execute {
            try { runCatching(cleanup) } finally { synchronized(gate) { releases-- } }
        }
    }

    fun close() = synchronized(gate) {
        if (!closed) {
            release()
            closed = true
            // Queued disposal and the active abandoned call finish on their owner. A blocking
            // JNI call is never interrupted or replaced by another worker in this service.
            executor.shutdown()
        }
    }
}
