package com.programmesport.adaptive

import android.os.Looper
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap

/** D20-only ephemeral delivery port. It retains the real production continuation, never a copied guard.
 * No device position, journal, persistence, SDK setting or production qualification flag is changed. */
internal class NativeMapManualRetryProbe private constructor() {
    private var firstHeld = false
    private var pending: (() -> Unit)? = null
    private var retry: (() -> Boolean)? = null
    private var currentGeneration = -1L
    private var heldGeneration = -1L
    private var acceptedGeneration = -1L
    private var acceptedCount = 0
    private var viewObserver: ((Long, MapView) -> Unit)? = null
    private var beforeInitialization: ((Long, MapView, MapLibreMap) -> Unit)? = null
    private fun main() = check(Looper.myLooper() == Looper.getMainLooper())
    fun observeConstruction(observer: (Long, MapView) -> Unit) { main(); viewObserver = observer }
    fun observeInitialization(observer: (Long, MapView, MapLibreMap) -> Unit) { main(); beforeInitialization = observer }
    fun constructed(generation: Long, view: MapView) { main(); viewObserver?.invoke(generation, view) }
    fun bindRetry(generation: Long, action: () -> Boolean) { main(); currentGeneration = generation; retry = action }
    fun captureRetry(): () -> Boolean { main(); return requireNotNull(retry) }
    fun generation(): Long { main(); return currentGeneration }
    fun requested(generation: Long, accepted: Boolean) {
        main()
        if (accepted) {
            if (acceptedGeneration != generation) { acceptedGeneration = generation; acceptedCount = 0 }
            acceptedCount++
        }
    }
    fun acceptedRetries(generation: Long): Int { main(); return if (generation == acceptedGeneration) acceptedCount else 0 }
    fun held(): Long? { main(); return heldGeneration.takeIf { pending != null } }
    fun dispatchInitialization(generation: Long, view: MapView, map: MapLibreMap, continuation: () -> Unit) {
        main()
        if (!firstHeld) { firstHeld = true; heldGeneration = generation; pending = continuation }
        else { beforeInitialization?.invoke(generation, view, map); continuation() }
    }
    fun releaseHeldInitialization() {
        main()
        val continuation = requireNotNull(pending)
        pending = null
        continuation()
    }
    fun close() { main(); pending = null; retry = null; viewObserver = null; beforeInitialization = null }
    override fun toString() = "NativeMapManualRetryProbe(REDACTED)"
    companion object {
        /** The instrumentation caller must first pass requireNativeD20Fixture. */
        fun forDebugFixture(optIn: Boolean): NativeMapManualRetryProbe? =
            if (optIn && BuildConfig.DEBUG && BuildConfig.D20_ISOLATED_FIXTURE) NativeMapManualRetryProbe() else null
    }
}
