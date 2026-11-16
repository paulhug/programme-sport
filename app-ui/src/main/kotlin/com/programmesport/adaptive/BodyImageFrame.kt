package com.programmesport.adaptive

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** A drawing witness, plus Android's hardware frame-commit callback on actual devices.
 * Commit means submitted to the swap chain, not a claim about physical photon timing.
 * The software fallback keeps accessibility/tests functional and is never a native timing visa.
 */
internal data class BodyImageFrame(val drawStartedNs: Long, val drawFinishedNs: Long,
    val committedElapsedNs: Long, val hardwareCommitted: Boolean, val silhouette: Boolean,
    val detailsComposedAtDraw: Boolean)

private class BodyImageCommit {
    val active = AtomicBoolean(true)
    val drawing = AtomicReference<Triple<Long, Long, Boolean>?>(null)
    val delivered = AtomicBoolean(false)
}

/** Tests only: Robolectric reports a hardware-accelerated view but never delivers frame commits,
 * so a test of the software witness must say so explicitly instead of waiting forever. */
internal val LocalBodyImageSoftwareWitness = staticCompositionLocalOf { false }

@Composable
internal fun rememberBodyImageCommit(key: Any?, enabled: Boolean, silhouette: Boolean,
    detailsComposed: Boolean, committed: (BodyImageFrame) -> Unit): (Long, Long) -> Unit {
    val view = LocalView.current
    val observer by rememberUpdatedState(committed)
    val detailsAtDraw by rememberUpdatedState(detailsComposed)
    val gate = remember(view, key, enabled, silhouette) { BodyImageCommit() }
    val hardware = view.isHardwareAccelerated && !LocalBodyImageSoftwareWitness.current
    val callback = remember(gate, hardware) { Runnable {
        val draw = gate.drawing.get()
        if (gate.active.get() && draw != null && gate.delivered.compareAndSet(false, true))
            observer(BodyImageFrame(draw.first, draw.second, SystemClock.elapsedRealtimeNanos(), hardware, silhouette, draw.third))
    } }
    DisposableEffect(view, gate, enabled, hardware) {
        // Register before drawing: registering inside Canvas would miss the current frame.
        val tree = view.viewTreeObserver
        if (enabled && hardware) tree.registerFrameCommitCallback(callback)
        onDispose {
            gate.active.set(false)
            view.removeCallbacks(callback)
            if (enabled && hardware && tree.isAlive)
                tree.unregisterFrameCommitCallback(callback)
        }
    }
    return remember(gate, enabled, callback) { { start, end ->
        if (enabled && gate.active.get() && gate.drawing.compareAndSet(null, Triple(start, end, detailsAtDraw)) && !hardware)
            view.post(callback)
    } }
}
