package com.programmesport.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/** Optional RAM-only observation of the actual UI timer; never a clock or readiness input. */
internal enum class MapOpeningTimingEvent {STATE,EFFECT_ENTER,RESUMED_ENTER,FRAME,EXPIRED,RESUMED_EXIT,EFFECT_EXIT}
internal data class MapOpeningTimingSample(
    val event:MapOpeningTimingEvent,val active:Boolean,val visible:Boolean,val inWindow:Boolean,
    val focused:Boolean,val initialized:Boolean,val lifecycle:Lifecycle.State,
    val frameNanos:Long?,val visibleElapsedNanos:Long,
)

/** D52 is presentation only: keep the actual map mounted for its late, current callback. */
@Composable
internal fun MapOpeningPresentation(
    initialized:Boolean,
    modifier:Modifier=Modifier,
    visible:Boolean=true,
    onUnavailableChanged:(Boolean)->Unit={},
    onTimingSample:((MapOpeningTimingSample)->Unit)?=null,
    onRetry:(()->Unit)?=null,
    content:@Composable ()->Unit,
) {
    val owner=LocalLifecycleOwner.current
    val window=LocalWindowInfo.current
    var inWindow by remember {mutableStateOf(false)}
    var expired by remember {mutableStateOf(false)}
    // Not Compose state: counting frames must not recompose the map on each frame.
    val visibleElapsed=remember {longArrayOf(0L)}
    val active=visible && inWindow && window.isWindowFocused
    // No observer means no sample/lambda allocation, clock read, IO or second frame consumer.
    val timingObserver=rememberUpdatedState<((MapOpeningTimingEvent,Long?)->Unit)?>(
        if(onTimingSample==null)null else {event,frame->onTimingSample(MapOpeningTimingSample(
            event,active,visible,inWindow,window.isWindowFocused,initialized,owner.lifecycle.currentState,
            frame,visibleElapsed[0]))})
    if(onTimingSample!=null)SideEffect {timingObserver.value?.invoke(MapOpeningTimingEvent.STATE,null)}
    LaunchedEffect(owner,initialized,active) {
        timingObserver.value?.invoke(MapOpeningTimingEvent.EFFECT_ENTER,null)
        try {
        if(initialized || !active || expired)return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            timingObserver.value?.invoke(MapOpeningTimingEvent.RESUMED_ENTER,null)
            try {
            var previous:Long?=null
            while(visibleElapsed[0]<5_000_000_000L) {
                withFrameNanos {now->
                    previous?.let {before->
                        visibleElapsed[0]=(visibleElapsed[0]+(now-before).coerceAtLeast(0L)).coerceAtMost(5_000_000_000L)
                    }
                    previous=now
                    timingObserver.value?.invoke(MapOpeningTimingEvent.FRAME,now)
                }
            }
            expired=true
            timingObserver.value?.invoke(MapOpeningTimingEvent.EXPIRED,null)
            } finally {timingObserver.value?.invoke(MapOpeningTimingEvent.RESUMED_EXIT,null)}
        }
        } finally {timingObserver.value?.invoke(MapOpeningTimingEvent.EFFECT_EXIT,null)}
    }
    val unavailable=!initialized && expired
    val changed by rememberUpdatedState(onUnavailableChanged)
    LaunchedEffect(unavailable) {changed(unavailable)}
    val motion=rememberSportMotion()
    Box(modifier.onGloballyPositioned {coordinates->
        val bounds=coordinates.boundsInWindow()
        inWindow=coordinates.isAttached && bounds.width>0f && bounds.height>0f
    }) {
        Box(Modifier.fillMaxSize().then(if(unavailable)Modifier.clearAndSetSemantics {
            this[SemanticsProperties.TestTag]="map-opening-content"
        } else Modifier.testTag("map-opening-content"))) {content()}
        AnimatedVisibility(unavailable,enter=EnterTransition.None,
            exit=if(motion)fadeOut(tween(200)) else ExitTransition.None) {
            MapOpeningUnavailable(onRetry)
        }
    }
}


/** The optional manual action stays absent until its caller's retirement qualification is admitted. */
@Composable
internal fun MapOpeningUnavailable(onRetry:(()->Unit)?=null) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)
                .pointerInput(Unit) {awaitPointerEventScope {while(true)awaitPointerEvent().changes.forEach {it.consume()}}}
                .padding(24.dp).testTag("map-opening-unavailable").semantics {liveRegion=LiveRegionMode.Polite},
                verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Text("La carte ne s'affiche pas.",style=MaterialTheme.typography.titleLarge,
                    color=MaterialTheme.colorScheme.onSurface,textAlign=TextAlign.Center)
                Text("Ta sortie et ton parcours ne sont pas touchés.",style=MaterialTheme.typography.bodyMedium,
                    color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
                onRetry?.let {retry->TextButton(retry) {Text("Réessayer")}}
            }
}
