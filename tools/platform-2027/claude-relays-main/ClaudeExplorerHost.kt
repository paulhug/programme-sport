package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import com.programmesport.anatomy.*
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.*
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PRÉPARATION PLATEFORME — NON NORMATIVE. Built on a worker before entering Composition.
 * No choice of exercise, guide, prescription, navigation or user data is made here. */
internal data class ClaudeExplorerHostAssets(val explorer: ExerciseExplorer,val taxonomy: AnatomyTaxonomy,
    val referenceBounds: Bounds,val codec: ClaudeExplorerSavedState,val selectionAllowed: (ExplorerState,TouchTarget)->Boolean)
internal suspend fun prepareClaudeExplorerHost(explorer: ExerciseExplorer,taxonomy: AnatomyTaxonomy,selectionAllowed: (ExplorerState,TouchTarget)->Boolean) = withContext(Dispatchers.Default) {
    // Warm the reducer's existing lazy frame on a worker, not on the first native pinch.
    explorer.reduce(ExplorerState(),ExplorerEvent.Pan(0f,0f))
    val box=explorer.scene(ExplorerState(layers=emptySet())).scene.viewBox
    require(listOf(box.left,box.top,box.right,box.bottom,box.width,box.height).all {it.isFinite()} && box.width>0 && box.height>0 && (box.width/box.height).isFinite())
    ClaudeExplorerHostAssets(explorer,taxonomy,box,ClaudeExplorerSavedState(explorer,taxonomy,box),selectionAllowed)
}

/** One label is either fully placed, or fully readable in a fallback flow. Never ellipsized or rewritten. */
internal data class ClaudeLabelPlacement(val index: Int,val bounds: Rect?)
internal fun placeClaudeLabels(labels: List<SceneLabel>,sizes: List<Pair<Int,Int>>,baselines: List<Float>,
    viewport: AndroidSceneViewport,width: Float,height: Float,badgeModelScale: Float=1f): List<ClaudeLabelPlacement> {
    require(labels.size==sizes.size && labels.size==baselines.size)
    require(width.isFinite() && height.isFinite() && width>0 && height>0 && badgeModelScale.isFinite() && badgeModelScale>0)
    val occupied=mutableListOf<Rect>()
    return labels.mapIndexed {i,label->
        val (w,h)=sizes[i];require(w>=0 && h>=0 && baselines[i].isFinite())
        val at=viewport.screen(label.at.x,label.at.y)
        var accepted:Rect?=null
        if(at!=null && w<=width && h<=height) {
            val left=at.first-(if(label.centered)w/2f else if(label.anchorEnd)w.toFloat() else 0f)
            val top=at.second-baselines[i]
            val attempts=if(label.movable) (height/h.coerceAtLeast(1)).toInt().coerceAtMost(128) else 0
            for(j in 0..attempts) {
                val dy=if(j==0)0f else ((j+1)/2)*(h+1f)*(if(j%2==1)1 else -1)
                val box=Rect(left,top+dy,left+w,top+dy+h)
                // A badge must fit its original circle; do not resize Claude's creative geometry.
                val badgeFits=label.style!=LabelStyle.BADGE || maxOf(w,h)<=26f*badgeModelScale*viewport.scale
                if(badgeFits && box.left>=0 && box.top>=0 && box.right<=width && box.bottom<=height && occupied.none {it.overlaps(box)}) {
                    accepted=box;occupied+=box;break
                }
            }
        }
        ClaudeLabelPlacement(i,accepted)
    }
}

/** CANDIDAT — NON INTÉGRÉ. Platform surface only; product controls/details/navigation are caller slots.
 * The caller owns sizing, text styles, loading/error presentation and any surrounding scroll.
 * All pedagogy, geometry, colors of DrawOps, hit priority and reducer remain Claude's. */
@Composable internal fun ClaudeExplorerHost(assets: ClaudeExplorerHostAssets,theme: AnatomyTheme,
    modifier: Modifier=Modifier,figureModifier: Modifier=Modifier,
    labelStyle: TextStyle=MaterialTheme.typography.bodySmall,
    badgeStyle: TextStyle=labelStyle,
    effect: ((ExplorerEffect)->Unit)?=null,
    unavailable: @Composable (Throwable?)->Unit={},
    content: @Composable (ClaudeExplorerRuntime,ClaudePreparedGuide)->Unit={_,_->}) {
    val runtime=rememberClaudeExplorerRuntime(assets.explorer,assets.taxonomy,effect,assets.codec)
    val requested=runtime.state.value
    val restorePending=runtime.restorePending
    var failure by remember(assets) {mutableStateOf<Throwable?>(null)}
    val prepared by produceState<ClaudePreparedGuide?>(null,assets,requested,theme,restorePending) {
        // Explicit main publication also works with a test/recomposition continuation interceptor.
        // prepareClaudeGuide itself performs all scene/visibility/native compilation on Default.
        withContext(Dispatchers.Main.immediate) {
            failure=null
            try {
                val next=prepareClaudeGuide(assets.explorer,requested,theme,assets.referenceBounds,restorePending,assets.selectionAllowed)
                value=next
            } catch(error: kotlinx.coroutines.CancellationException) {throw error}
              catch(error: Exception) {value=null;failure=error}
        }
    }
    val frame=prepared
    // A worker can invalidate a hidden selection. No reducer event/effect is replayed on restore.
    LaunchedEffect(frame,requested) {
        frame?.let(runtime::acceptRestore)
    }
    Column(modifier.semantics {isTraversalGroup=true}) {
        if(frame==null || frame.owner!==assets.explorer || frame.theme!=theme) {
            unavailable(failure)
        } else {
            // Retain the last painted frame while the next worker result arrives. Only exact-state
            // gestures/target semantics are enabled, and the Canvas node is not removed mid-gesture.
            ClaudeExplorerFigure(runtime,frame,theme,figureModifier,labelStyle,badgeStyle,assets.referenceBounds)
            content(runtime,frame)
        }
    }
}

@Composable private fun ClaudeExplorerFigure(runtime: ClaudeExplorerRuntime,frame: ClaudePreparedGuide,theme: AnatomyTheme,
    modifier: Modifier,labelStyle: TextStyle,badgeStyle: TextStyle,referenceBounds: Bounds) {
    val badgeModelScale=referenceBounds.width/1000f
    val state=frame.state;val box=frame.scene.scene.viewBox
    val measurer=rememberTextMeasurer()
    val density=LocalDensity.current
    val palette=AnatomyPalette2027.of(theme)
    val foreground=Color(palette.fiber.value)
    val layouts=remember(frame.scene.scene.labels,labelStyle,badgeStyle,density.fontScale,measurer) {
        frame.scene.scene.labels.map {label->
            val style=(if(label.style==LabelStyle.BADGE)badgeStyle else labelStyle)
                .let {if(label.emphasis)it.copy(fontWeight=FontWeight.Bold) else it}
                .copy(platformStyle=PlatformTextStyle(includeFontPadding=true))
            val natural=measurer.measure(AnnotatedString(label.text),style=style,softWrap=false,constraints=Constraints())
            // Paragraph width is fractional; rounding down may clip a glyph's last pixel.
            if(natural.hasVisualOverflow) measurer.measure(AnnotatedString(label.text),style=style,softWrap=false,
                constraints=Constraints(minWidth=ceil(natural.multiParagraph.width).toInt(),minHeight=ceil(natural.multiParagraph.height).toInt()))
            else natural
        }
    }
    Column {
        BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(box.width/box.height).background(Color(frame.scene.scene.background.value))) {
            val width=constraints.maxWidth.toFloat();val height=constraints.maxHeight.toFloat()
            val transform=ClaudeExplorerViewport.create(frame,referenceBounds,width,height)
            if(transform!=null) {
                val viewport=transform.native
                val placements=remember(frame,viewport,width,height,layouts) {placeClaudeLabels(frame.scene.scene.labels,
                    layouts.map {it.size.width to it.size.height},layouts.map {it.firstBaseline},viewport,width,height,badgeModelScale)}
                // Gesture coroutines keep their identity during frame preparation; closures read current exact frames.
                val currentFrame by rememberUpdatedState(frame)
                val currentViewport by rememberUpdatedState(viewport)
                Canvas(Modifier.fillMaxSize().testTag("claude-explorer-host-figure")
                    .claudeExplorerSemantics(runtime,frame)
                    .semantics {traversalIndex=0f;contentDescription=frame.scene.scene.contentDescriptionFr+" "+runtime.explorer.describe(state)}
                    .pointerInput(runtime) {detectTapGestures(onTap={p->runtime.tap(currentFrame,currentViewport,p.x,p.y)},
                        onDoubleTap={p->if(currentFrame.owner===runtime.explorer && currentFrame.state==runtime.state.value)
                            currentViewport.model(p.x,p.y)?.let {runtime.dispatch(ExplorerEvent.DoubleTap(Point(it.first,it.second)))}})}
                    .pointerInput(runtime) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed=false)
                            var zoomAccum=1f;var panAccum=Offset.Zero;var owned=false
                            do {
                                val event=awaitPointerEvent()
                                if(event.changes.any {it.isConsumed}) break
                                val zoom=event.calculateZoom();val pan=event.calculatePan()
                                zoomAccum*=zoom;panAccum+=pan
                                val zoomMotion=abs(1-zoomAccum)*event.calculateCentroidSize(useCurrent=false)
                                if(!owned) owned=zoomMotion>viewConfiguration.touchSlop ||
                                    (runtime.state.value.zoom>1f && panAccum.getDistance()>viewConfiguration.touchSlop)
                                if(owned) {
                                    val center=event.calculateCentroid(useCurrent=false)
                                    runtime.transform(currentFrame,currentViewport,zoom,center.x,center.y,pan.x,pan.y)
                                    event.changes.forEach {it.consume()}
                                }
                            } while(event.changes.any {it.pressed})
                        }
                    }) {
                    drawIntoCanvas {frame.replay.draw(it.nativeCanvas,size.width,size.height,state.zoom,transform.replayPanX,transform.replayPanY)}
                    placements.forEach {p->p.bounds?.let {b->
                        val label=frame.scene.scene.labels[p.index]
                        drawText(layouts[p.index],color=when(label.style) {
                            LabelStyle.BADGE->Color.White;LabelStyle.FAULT->Color(GuideVisual2027.FAULT_RED.value)
                            else->foreground},topLeft=Offset(b.left,b.top))
                    }}
                }

            }
        }
        // A full text flow is the safe fallback and accessibility equivalent at every scale/zoom.
        // Consumer may replace this slot in a future adopted host; no text is abbreviated.
        frame.scene.scene.labels.forEachIndexed {index,label->
            val marker=if(label.style==LabelStyle.BADGE)frame.scene.markers.firstOrNull {it.number.toString()==label.text} else null
            val full=if(marker!=null) "${label.text} · ${marker.titleFr}" else label.text
            Text(full,style=(if(label.style==LabelStyle.BADGE)badgeStyle else labelStyle).copy(platformStyle=PlatformTextStyle(includeFontPadding=true)),
                modifier=Modifier.fillMaxWidth().testTag("claude-explorer-label-$index").semantics {traversalIndex=1f+index})
        }
        frame.scene.scene.legend.forEach { (role,names)->
            Text(role.labelFr+" : "+names.joinToString(),style=labelStyle,modifier=Modifier.fillMaxWidth().semantics {traversalIndex=100f})
        }
        frame.scene.scene.notVisibleFr.forEach {name->Text(name,style=labelStyle,modifier=Modifier.fillMaxWidth())}
    }
}

/** CANDIDAT — NON INTÉGRÉ. A future graph entry supplies an opaque request identity containing
 * every input to its loader (exercise/guide/prescribed timeline/version). No demo data or fallback guide.
 * The loaded exact codec key is checked independently of this caller key. Rendering is also a slot. */
internal data class ClaudeExplorerHostRequest(val explorer: ExerciseExplorer,val taxonomy: AnatomyTaxonomy,
    val selectionAllowed: (ExplorerState,TouchTarget)->Boolean)
internal sealed interface ClaudeExplorerLoad {
    data object Pending: ClaudeExplorerLoad
    data class Ready(val assets: ClaudeExplorerHostAssets): ClaudeExplorerLoad
    data class Failed(val cause: Exception): ClaudeExplorerLoad
}
@Composable internal fun ClaudeExplorerEntry(requestIdentity: Any,
    load: suspend ()->ClaudeExplorerHostRequest,content: @Composable (ClaudeExplorerLoad)->Unit) {
    val loader=remember(requestIdentity) {load}
    val result by produceState<Pair<Any,ClaudeExplorerLoad>>(requestIdentity to ClaudeExplorerLoad.Pending,requestIdentity) {
        withContext(Dispatchers.Main.immediate) {
            value=requestIdentity to ClaudeExplorerLoad.Pending
            try {
                value=requestIdentity to withContext(Dispatchers.Default) {
                    val request=loader()
                    ClaudeExplorerLoad.Ready(prepareClaudeExplorerHost(request.explorer,request.taxonomy,request.selectionAllowed))
                }
            } catch(error:kotlinx.coroutines.CancellationException) {throw error}
              catch(error:Exception) {value=requestIdentity to ClaudeExplorerLoad.Failed(error)}
        }
    }
    content(if(result.first==requestIdentity)result.second else ClaudeExplorerLoad.Pending)
}
