package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.visual.explorer.*

/**
 * ADAPTÉ PAR CLAUDE (2026-10-09, préparation Work `7c90ff3`) : frontière état/effets de l'explorateur —
 * état sauvegardé, cycle de vie (pause hors RESUMED, première image à delta nul), mouvement réduit,
 * retours natifs sans rejeu, validation de la sélection restaurée. Gestes, toucher et sémantique
 * sont dans l'hôte Claude (`ExerciseExplorer2027.kt`), par `ExplorerEvent.SelectTarget` : le pont
 * temporaire `accessibleSelect` et les gestes du candidat ne sont pas repris.
 */
internal class ClaudeExplorerRuntime(val explorer: ExerciseExplorer,val state: MutableState<ExplorerState>,
    private val effect: (ExplorerEffect)->Unit, restored: Boolean=false) {
    var restorePending=restored; private set
    fun acceptRestore(frame: ClaudePreparedGuide) {
        if(restorePending && frame.owner===explorer && frame.requested==state.value && frame.restoreValidated) {
            state.value=frame.state;restorePending=false
        }
    }
    private val clock=ForegroundFrameClock()
    var foreground=false; private set
    fun lifecycle(resumed: Boolean) {
        foreground=resumed;clock.reset()
        if(!resumed) state.value=state.value.copy(playing=false,scrubbing=false)
    }
    fun reduced(on: Boolean) {clock.reset();state.value=state.value.copy(reducedMotion=on,playing=state.value.playing && !on)}
    fun dispatch(event: ExplorerEvent) {
        if(!foreground || !event.isFinite()) return
        if(event==ExplorerEvent.Play || event==ExplorerEvent.Pause) clock.reset()
        val (next,effects)=explorer.reduce(state.value,event)
        state.value=next;effects.forEach(effect) // only live events; saved state contains no effect queue
    }
    fun frame(nanos: Long) {
        if(!foreground || !state.value.playing || state.value.reducedMotion) {clock.reset();return}
        val delta=clock.frame(nanos)
        if(delta>0f) dispatch(ExplorerEvent.Tick(delta))
    }
}

@Composable internal fun rememberClaudeExplorerRuntime(explorer: ExerciseExplorer,taxonomy: AnatomyTaxonomy,
    effect: ((ExplorerEffect)->Unit)? = null, preparedCodec: ClaudeExplorerSavedState? = null): ClaudeExplorerRuntime {
    val codec=remember(explorer,preparedCodec) {preparedCodec ?: ClaudeExplorerSavedState(explorer,taxonomy)}
    val reduced=!rememberSportMotion()
    val nativeEffect=rememberClaudeExplorerEffects()
    val currentEffect by rememberUpdatedState(effect ?: nativeEffect)
    val state=rememberSaveable(codec.key,stateSaver=codec.saver(reduced)) {mutableStateOf(ExplorerState(reducedMotion=reduced))}
    val runtime=remember(explorer,codec.key,state) {ClaudeExplorerRuntime(explorer,state,{currentEffect(it)},codec.consumeRestoreFlag())}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(runtime,lifecycle) {
        val observer=LifecycleEventObserver {_,_->runtime.lifecycle(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
        val attach=ExplorerLifecycleAttach(lifecycle,observer) { resumed ->
            runtime.lifecycle(if(resumed) lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) else false)
        }
        attach.start()
        onDispose { attach.dispose() }
    }
    LaunchedEffect(runtime,reduced) {runtime.reduced(reduced)}
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(runtime,state.value.playing,reduced,lifecycleState) {
        if(state.value.playing && !reduced && lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
            while(true) withFrameNanos {runtime.frame(it)}
    }
    return runtime
}

/**
 * Binds the explorer to a lifecycle on the main looper only. A posted bind that runs after
 * dispose must not call addObserver: the disposed flag is set at the start of dispose, before
 * any deferred unbind. LifecycleRegistry's main-thread check stays in force.
 */
internal class ExplorerLifecycleAttach(
    private val lifecycle: Lifecycle,
    private val observer: LifecycleEventObserver,
    private val publish: (Boolean) -> Unit,
) {
    private val disposed = java.util.concurrent.atomic.AtomicBoolean(false)
    private val main = Looper.getMainLooper()
    fun bind() {
        if (disposed.get()) return
        publish(true)
        lifecycle.addObserver(observer)
    }
    fun unbind() {
        lifecycle.removeObserver(observer)
        publish(false)
    }
    fun start() {
        if (Looper.myLooper() == main) bind() else Handler(main).post { bind() }
    }
    fun dispose() {
        disposed.set(true)
        if (Looper.myLooper() == main) unbind() else Handler(main).post { unbind() }
    }
}

/** Live Android effects only. LocalSportHaptics is supplied by Work's user setting; native feedback also respects Android. */
@Suppress("DEPRECATION")
@Composable private fun rememberClaudeExplorerEffects(): (ExplorerEffect)->Unit {
    val view=LocalView.current
    val haptic=LocalHapticFeedback.current
    val enabled by rememberUpdatedState(LocalSportHaptics.current)
    return remember(view,haptic) { {effect->when(effect) {
        is ExplorerEffect.Announce->view.announceForAccessibility(effect.textFr)
        is ExplorerEffect.Haptic->if(enabled) haptic.performHapticFeedback(
            if(effect.kind==HapticKind.LIMIT) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    } } }
}
