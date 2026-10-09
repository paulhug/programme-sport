package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.anatomy.*
import com.programmesport.visual.BenchPress
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeExplorerRelayTest {
    @get:Rule val compose=createComposeRule()
    private val a=AnatomyV2.default
    private val guide=Guides.of("bench")!!
    private val explorer=ExerciseExplorer(guide,BenchPress,a.taxonomy,a.exercises)
    @Test fun versionedStateRejectsWrongGuideTempoAndCorruptionAndRestoresPausedWithoutEffects() {
        val codec=ClaudeExplorerSavedState(explorer,a.taxonomy)
        val input=ExplorerState(t=2f,playing=true,scrubbing=true,zoom=2f,panX=10f,selection=Selection.Error(guide.errors.first().id))
        val encoded=codec.encode(input);val restored=codec.decode(encoded,true)!!
        assertEquals(input.t,restored.t,0f);assertEquals(input.selection,restored.selection)
        assertFalse(restored.playing);assertFalse(restored.scrubbing);assertTrue(restored.reducedMotion)
        assertNull(codec.decode(encoded.replace("\"version\":1","\"version\":2"),false))
        assertNull(codec.decode("{broken",false))
        val slower=ExerciseExplorer(guide,BenchPress,a.taxonomy,a.exercises,explorer.timeline.withPrescription(4f,1f,null,0f))
        assertNull(ClaudeExplorerSavedState(slower,a.taxonomy).decode(encoded,false))
        val revised=ExerciseExplorer(guide.copy(summaryFr=guide.summaryFr+" SYNTHETIC revision"),BenchPress,a.taxonomy,a.exercises)
        assertNull(ClaudeExplorerSavedState(revised,a.taxonomy).decode(encoded,false))
        val invalidMuscle=codec.decode(codec.encode(input.copy(selection=Selection.Muscle("synthetic-invalid"))),false)!!
        assertNull(invalidMuscle.selection)
    }
    @Test fun nativeInverseHitTestStaleSceneGuardFiniteReplayAndLifecycleClock():Unit=runBlocking {
        val effects=mutableListOf<ExplorerEffect>();val state=mutableStateOf(ExplorerState())
        val runtime=ClaudeExplorerRuntime(explorer,state,effects::add);runtime.lifecycle(true)
        val frame=prepareClaudeGuide(explorer,state.value,AnatomyTheme.LIGHT)
        val marker=frame.scene.touch.first {it.target is TouchTarget.Marker}
        val box=frame.scene.scene.viewBox
        val viewport=AndroidSceneViewport.create(box.left,box.top,box.right,box.bottom,1080f,720f)!!
        val pixel=viewport.screen(marker.center.x,marker.center.y)!!
        runtime.tap(frame,viewport,pixel.first,pixel.second)
        assertEquals(Selection.Marker((marker.target as TouchTarget.Marker).anchor),state.value.selection)
        val selected=state.value
        runtime.tap(frame,viewport,0f,0f) // the frame is now stale, even though its numbers are finite
        assertEquals(selected,state.value)
        val other=ExerciseExplorer(guide.copy(summaryFr=guide.summaryFr+" SYNTHETIC other guide"),BenchPress,a.taxonomy,a.exercises)
        val anotherFrame=prepareClaudeGuide(other,state.value,AnatomyTheme.LIGHT)
        runtime.tap(anotherFrame,viewport,pixel.first,pixel.second)
        assertEquals(selected,state.value) // identical state values cannot authorize geometry from another guide
        runtime.dispatch(ExplorerEvent.Play);runtime.frame(1_000_000_000);runtime.frame(1_016_000_000)
        val position=state.value.t;runtime.lifecycle(false);runtime.frame(90_000_000_000)
        assertEquals(position,state.value.t,0f);assertFalse(state.value.playing)
        runtime.lifecycle(true);runtime.dispatch(ExplorerEvent.Play);runtime.frame(90_000_000_000)
        assertEquals(position,state.value.t,0f)
        runtime.reduced(true);runtime.dispatch(ExplorerEvent.Play);assertFalse(state.value.playing)
        val bitmap=Bitmap.createBitmap(360,480,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(bitmap);val saved=canvas.saveCount
            frame.replay.draw(canvas,360f,480f,2f,5f,10f)
            frame.replay.draw(canvas,Float.NaN,480f)
            assertEquals(saved,canvas.saveCount)
            assertThrows(IllegalArgumentException::class.java) {NativeDrawOps.compile(listOf(frame.scene.scene.ops),emptyList(),box)}
            assertThrows(IllegalArgumentException::class.java) {NativeDrawOps.compile(listOf(frame.scene.scene.ops),listOf(Float.NaN to 0f),box)}
            assertThrows(IllegalArgumentException::class.java) {NativeDrawOps.compile(emptyList(),emptyList(),box.copy(right=Float.POSITIVE_INFINITY))}
        } finally {bitmap.recycle()}
    }
    @Test fun composeSavedStateAndSemanticStepsSurviveRecreationWithoutEffectReplay() {
        val owner=object:LifecycleOwner {val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry}
        owner.registry.currentState=Lifecycle.State.RESUMED
        val restoration=StateRestorationTester(compose);val effects=mutableListOf<ExplorerEffect>()
        lateinit var runtime:ClaudeExplorerRuntime
        var prepared:ClaudePreparedGuide?=null
        restoration.setContent {CompositionLocalProvider(LocalLifecycleOwner provides owner) {MaterialTheme {
            runtime=rememberClaudeExplorerRuntime(explorer,a.taxonomy,effects::add)
            val state=runtime.state.value
            val frame by produceState<ClaudePreparedGuide?>(null,state) {value=prepareClaudeGuide(explorer,state,AnatomyTheme.DARK)}
            prepared=frame
            frame?.let {preparedFrame->Canvas(Modifier.size(300.dp).testTag("relay-explorer").claudeExplorerSemantics(runtime,preparedFrame)) {
                drawIntoCanvas {preparedFrame.replay.draw(it.nativeCanvas,size.width,size.height,state.zoom,state.panX,state.panY)}
            } }
        } } }
        compose.awaitOrDump("worker scene prepared") {prepared!=null}
        val node=compose.onNodeWithTag("relay-explorer")
        val next=node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first {it.label=="Étape suivante"}
        compose.runOnIdle {next.action()}
        compose.awaitOrDump("semantic step rendered") {prepared?.state==runtime.state.value}
        val position=runtime.state.value.t;val count=effects.size
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitOrDump("restored scene prepared") {prepared?.state==runtime.state.value}
        assertEquals(position,runtime.state.value.t,0f);assertFalse(runtime.state.value.playing);assertEquals(count,effects.size)
        compose.onNodeWithTag("relay-explorer").performSemanticsAction(SemanticsActions.SetProgress) {it(1.2f)}
        assertEquals(1.2f,runtime.state.value.t,.001f)
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.STARTED}
        assertFalse(runtime.foreground);assertFalse(runtime.state.value.playing)
    }
    @Test fun newNativeGuardsAcceptExistingGuidesAndRejectNonFinitePathPaintLabelAndTouchData():Unit=runBlocking {
        for(motion in ExerciseMotions.ALL) for(theme in AnatomyTheme.entries) {
            val model=ExerciseExplorer(Guides.of(motion.exerciseId)!!,motion,a.taxonomy,a.exercises)
            val frame=prepareClaudeGuide(model,ExplorerState(),theme)
            assertTrue(frame.scene.scene.ops.isNotEmpty())
        }
        val frame=prepareClaudeGuide(explorer,ExplorerState(),AnatomyTheme.LIGHT)
        val fill=frame.scene.scene.ops.filterIsInstance<DrawOp.FillPath>().first()
        for(bad in listOf(fill.copy(alpha=Float.NaN),fill.copy(path=VectorPath.of(listOf(PathCommand.MoveTo(Float.POSITIVE_INFINITY,0f)))),
            fill.copy(fill=Fill.Radial(Float.NaN,0f,1f,listOf(0f to Argb(0),1f to Argb(0)))))) {
            assertThrows(IllegalArgumentException::class.java) {NativeDrawOps.compile(listOf(listOf(bad)),listOf(0f to 0f),frame.scene.scene.viewBox)}
        }
        val label=frame.scene.scene.labels.first()
        assertThrows(IllegalArgumentException::class.java) {requireNativeGuide(frame.scene.copy(scene=frame.scene.scene.copy(labels=listOf(label.copy(at=Point(Float.NaN,0f))))))}
        val zone=frame.scene.touch.first()
        assertThrows(IllegalArgumentException::class.java) {requireNativeGuide(frame.scene.copy(touch=listOf(zone.copy(center=Point(0f,Float.POSITIVE_INFINITY)))))}
    }
}
