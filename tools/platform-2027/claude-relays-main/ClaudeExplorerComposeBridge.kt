package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.Point
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.TouchTarget

/** CANDIDAT — NON INTÉGRÉ. State/effect boundary only. The host keeps Claude's layout, renderer, labels, and pedagogy. */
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
    fun tap(frame: ClaudePreparedGuide,viewport: AndroidSceneViewport,x: Float,y: Float) {
        if(frame.owner!==explorer || frame.state!=state.value) return
        viewport.model(x,y)?.let {
            val point=Point(it.first,it.second)
            // Same ordered hit zones as GuideVisual2027.hit; no scene regeneration on the main thread.
            accessibleSelect(frame.scene.touch.firstOrNull {zone->zone.contains(point)}?.target,frame)
        }
    }
    fun pan(frame: ClaudePreparedGuide,viewport: AndroidSceneViewport,dx: Float,dy: Float) {
        if(frame.owner!==explorer || frame.state!=state.value) return
        // Claude Pan divides by zoom: its input is the delta at zoom=1, not the already zoomed model delta.
        viewport.delta(dx,dy)?.let { dispatch(ExplorerEvent.Pan(it.first*state.value.zoom,it.second*state.value.zoom)) }
    }
    fun pinch(frame: ClaudePreparedGuide,viewport: AndroidSceneViewport,factor: Float,x: Float,y: Float) {
        if(frame.owner!==explorer || frame.state!=state.value) return
        viewport.model(x,y)?.let { dispatch(ExplorerEvent.Pinch(factor,Point(it.first,it.second))) }
    }
    /** Temporary SelectTarget bridge, candidate only: Claude may replace/reject it. */
    fun transform(frame: ClaudePreparedGuide,viewport: AndroidSceneViewport,factor: Float,x: Float,y: Float,dx: Float,dy: Float) {
        if(frame.owner!==explorer || frame.state!=state.value || !listOf(factor,x,y,dx,dy).all {it.isFinite()} || factor<=0f) return
        val point=viewport.model(x,y) ?: return
        val delta=viewport.delta(dx,dy) ?: return
        val initialZoom=state.value.zoom
        if(factor!=1f) dispatch(ExplorerEvent.Pinch(factor,Point(point.first,point.second)))
        // One live event batch: the original verified viewport describes both deltas.
        // Do not re-authorize another frame after the first event has changed the state.
        if(dx!=0f || dy!=0f) dispatch(ExplorerEvent.Pan(delta.first*initialZoom,delta.second*initialZoom))
    }
    fun accessibleSelect(target: TouchTarget?,frame: ClaudePreparedGuide) {
        if(frame.owner!==explorer || frame.state!=state.value) return
        val scene=frame.scene
        if(!foreground || (target!=null && scene.touch.none {it.target==target})) return
        val selected=when(target) {
            is TouchTarget.Marker->Selection.Marker(target.anchor)
            is TouchTarget.Joint->Selection.Joint(target.code)
            is TouchTarget.Muscle->Selection.Muscle(target.structure)
            null->null
        }
        if(selected==state.value.selection) return
        state.value=state.value.copy(selection=selected)
        effect(ExplorerEffect.Haptic(HapticKind.SELECTION));effect(ExplorerEffect.Announce(selected?.let {explorer.info(it).titleFr} ?: "Sélection effacée"))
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
        runtime.lifecycle(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED));lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer);runtime.lifecycle(false)}
    }
    LaunchedEffect(runtime,reduced) {runtime.reduced(reduced)}
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(runtime,state.value.playing,reduced,lifecycleState) {
        if(state.value.playing && !reduced && lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
            while(true) withFrameNanos {runtime.frame(it)}
    }
    return runtime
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

/** All gesture-only actions have semantic alternatives using the same reducer. No extra product UI. */
internal fun Modifier.claudeExplorerSemantics(runtime: ClaudeExplorerRuntime,frame: ClaudePreparedGuide): Modifier = semantics {
    val explorer=runtime.explorer;val state=runtime.state.value
    contentDescription=explorer.describe(state)
    stateDescription=(if(state.playing) "Lecture" else "En pause") + "; " + state.roles.joinToString {when(it) {
        com.programmesport.anatomy.MuscleRole.PRIMARY->"principal";com.programmesport.anatomy.MuscleRole.SECONDARY->"secondaire";com.programmesport.anatomy.MuscleRole.STABILIZER->"stabilisateur"}}
    progressBarRangeInfo=ProgressBarRangeInfo(state.t,0f..explorer.timeline.durationS)
    setProgress {t->if(t.isFinite()) {runtime.dispatch(ExplorerEvent.ScrubStart(t/explorer.timeline.durationS));runtime.dispatch(ExplorerEvent.ScrubEnd);true} else false}
    customActions=buildList {
        add(CustomAccessibilityAction(if(state.playing) "Pause" else "Lire") {runtime.dispatch(if(state.playing) ExplorerEvent.Pause else ExplorerEvent.Play);true})
        add(CustomAccessibilityAction("Étape suivante") {runtime.dispatch(ExplorerEvent.NextStep);true})
        add(CustomAccessibilityAction("Étape précédente") {runtime.dispatch(ExplorerEvent.PreviousStep);true})
        add(CustomAccessibilityAction("Effacer la sélection") {runtime.dispatch(ExplorerEvent.ClearSelection);true})
        if(frame.owner===explorer && frame.state==state) {
            val box=frame.scene.scene.viewBox
            val center=Point((box.left.toDouble()/2+box.right/2+state.panX).toFloat(),(box.top.toDouble()/2+box.bottom/2+state.panY).toFloat())
            add(CustomAccessibilityAction("Réinitialiser le zoom") {if(state.zoom>1.01f)runtime.dispatch(ExplorerEvent.DoubleTap(center));true})
            add(CustomAccessibilityAction("Zoomer") {runtime.dispatch(ExplorerEvent.Pinch(1.25f,center));true})
            add(CustomAccessibilityAction("Dézoomer") {runtime.dispatch(ExplorerEvent.Pinch(.8f,center));true})
            listOf("Déplacer à gauche" to (-box.width/10 to 0f),"Déplacer à droite" to (box.width/10 to 0f),
                "Déplacer vers le haut" to (0f to -box.height/10),"Déplacer vers le bas" to (0f to box.height/10)).forEach {(label,delta)->
                add(CustomAccessibilityAction(label) {runtime.dispatch(ExplorerEvent.Pan(delta.first,delta.second));true})
            }
        }
        explorer.timeline.segments.forEach {segment->add(CustomAccessibilityAction("${segment.phase.labelFr} : ${segment.phase.cueFr}") {
            runtime.dispatch(ExplorerEvent.ScrubStart((segment.startS+segment.seconds/2)/explorer.timeline.durationS));runtime.dispatch(ExplorerEvent.ScrubEnd);true})}
        com.programmesport.anatomy.MuscleRole.entries.forEach {role->add(CustomAccessibilityAction(when(role) {
            com.programmesport.anatomy.MuscleRole.PRIMARY->"Muscle principal";com.programmesport.anatomy.MuscleRole.SECONDARY->"Muscle secondaire";com.programmesport.anatomy.MuscleRole.STABILIZER->"Stabilisateur"}) {runtime.dispatch(ExplorerEvent.ToggleRole(role));true})}
        Layer.entries.forEach {layer->add(CustomAccessibilityAction(layer.labelFr) {runtime.dispatch(ExplorerEvent.ToggleLayer(layer));true})}
        explorer.guide.errors.forEach {error->add(CustomAccessibilityAction(error.titleFr) {runtime.dispatch(ExplorerEvent.SelectError(error.id));true})}
        if(frame.owner===explorer && frame.state==state) frame.scene.touch.distinctBy {it.target}.forEach {zone->
            val label=when(val target=zone.target) {
                is TouchTarget.Marker->explorer.info(Selection.Marker(target.anchor)).titleFr
                is TouchTarget.Joint->explorer.info(Selection.Joint(target.code)).titleFr
                is TouchTarget.Muscle->explorer.info(Selection.Muscle(target.structure)).let {listOfNotNull(it.titleFr,it.subtitleFr).joinToString(" · ")}
            }
            add(CustomAccessibilityAction(label) {runtime.accessibleSelect(zone.target,frame);true})
        }
    }
}
