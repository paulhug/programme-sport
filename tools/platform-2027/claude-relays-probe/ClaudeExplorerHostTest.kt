package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import java.io.File
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.anatomy.*
import com.programmesport.visual.*
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class,qualifiers="w720dp-h1280dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeExplorerHostTest {
    @get:Rule val compose=createComposeRule()
    private val anatomy=AnatomyV2.default
    private fun assets(id:String)=runBlocking {prepareClaudeExplorerHost(
        ExerciseExplorer(Guides.of(id)!!,ExerciseMotions.of(id)!!,anatomy.taxonomy,anatomy.exercises),anatomy.taxonomy,ClaudeCatalogSelectionPolicy(id,anatomy.taxonomy,anatomy.exercises))}

    @Test fun fiveGuidesTwoThemesAllTextScalesAndWidthsDrawAndKeepFullLabelFlow() {
        val fixtures=Guides.IDS.map(::assets)
        var current by mutableStateOf(fixtures.first())
        var theme by mutableStateOf(AnatomyTheme.LIGHT)
        var scale by mutableFloatStateOf(1f)
        var width by mutableIntStateOf(320)
        var frame:ClaudePreparedGuide?=null
        compose.setContent {MaterialTheme {CompositionLocalProvider(LocalDensity provides Density(1f,scale)) {
            Column(Modifier.width(width.dp).testTag("host-proof").verticalScroll(rememberScrollState())) {
                ClaudeExplorerHost(current,theme,content={_,f->frame=f})
            }
        }}}
        for(fixture in fixtures) for(t in AnatomyTheme.entries) for(font in listOf(1f,1.5f,2f)) for(w in listOf(280,600)) {
            compose.runOnIdle {frame=null;current=fixture;theme=t;scale=font;width=w}
            compose.awaitOrDump("host frame ${fixture.explorer.guide.exerciseId}/$t/$font/$w") {frame?.owner===fixture.explorer && frame?.theme==t}
            val actual=frame!!
            compose.onNodeWithTag("claude-explorer-host-figure").assertExists()
            actual.scene.scene.labels.forEachIndexed {i,label->
                val node=compose.onNodeWithTag("claude-explorer-label-$i",useUnmergedTree=true)
                node.assertExists()
                assertEquals(1f+i,node.fetchSemanticsNode().config[SemanticsProperties.TraversalIndex],0f)
                node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {get->
                    val result=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    assertTrue(get(result));val layout=result.single()
                    assertTrue(layout.layoutInput.text.text.contains(label.text))
                    assertFalse("Text clipped $label/$w/$font: ${layout.layoutInput.text.text} / ${layout.size} / ${layout.layoutInput.constraints} / lines=${layout.lineCount} / width=${layout.didOverflowWidth} / height=${layout.didOverflowHeight}",layout.hasVisualOverflow)
                    assertEquals(layout.layoutInput.text.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=false))
                }
            }
            if(fixture.explorer.guide.exerciseId in listOf("bench","pullup") && t==AnatomyTheme.DARK && font==2f && w==280) {
                val target=compose.onNodeWithTag("claude-explorer-host-figure").captureToImage().asAndroidBitmap()
                val bg=actual.scene.scene.background.value.toInt()
                assertTrue("Native model actually drawn",(4 until target.width step 8).any {x->(4 until target.height step 8).any {y->target.getPixel(x,y)!=bg}})
                val output=File("build/reports/platform-2027-host/${fixture.explorer.guide.exerciseId}-dark-text2-sdk${Build.VERSION.SDK_INT}.png")
                output.parentFile.mkdirs();output.outputStream().use {compose.onNodeWithTag("host-proof").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it)}
            }

        }
    }

    @Test fun exactHostRecreationLifecycleSemanticRolesAndPhaseDoNotReplayEffects() {
        val model=assets("bench")
        val owner=object:LifecycleOwner {val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry}
        owner.registry.currentState=Lifecycle.State.RESUMED
        val restore=StateRestorationTester(compose)
        val effects=mutableListOf<ExplorerEffect>()
        var runtime:ClaudeExplorerRuntime?=null;var frame:ClaudePreparedGuide?=null
        restore.setContent {CompositionLocalProvider(LocalLifecycleOwner provides owner) {MaterialTheme {
            Column(Modifier.width(360.dp).verticalScroll(rememberScrollState())) {
                ClaudeExplorerHost(model,AnatomyTheme.DARK,effect=effects::add,content={r,f->runtime=r;frame=f})
            }
        }}}
        compose.awaitOrDump("host initial frame") {frame!=null}
        fun action(label:String) {
            val selected=compose.onNodeWithTag("claude-explorer-host-figure").fetchSemanticsNode().config[SemanticsActions.CustomActions].first {it.label==label}
            compose.runOnIdle {selected.action()}
            compose.awaitOrDump("host action $label") {frame?.state==runtime?.state?.value}
        }
        action("Étape suivante");action("Zoomer");action("Muscle secondaire")
        assertFalse(MuscleRole.SECONDARY in runtime!!.state.value.roles)
        val visible=frame!!.scene.touch.first {it.target is TouchTarget.Marker}
        compose.runOnIdle {runtime!!.accessibleSelect(visible.target,frame!!)}
        compose.awaitOrDump("selected target") {frame?.state==runtime?.state?.value}
        // A live layer change remains Claude's reducer behavior: no automatic selection rewrite.
        action("Repères")
        assertEquals(Selection.Marker((visible.target as TouchTarget.Marker).anchor),runtime!!.state.value.selection)
        action("Repères")
        val saved=runtime!!.state.value;val count=effects.size
        restore.emulateSavedInstanceStateRestore()
        compose.awaitOrDump("host restored exact frame") {frame?.owner===model.explorer && frame?.state==runtime?.state?.value}
        assertEquals(saved,runtime!!.state.value);assertEquals(count,effects.size)
        compose.mainClock.autoAdvance=false
        compose.runOnIdle {runtime!!.dispatch(ExplorerEvent.Play);runtime!!.frame(1_000_000_000);runtime!!.frame(1_016_000_000)
            owner.registry.currentState=Lifecycle.State.STARTED}
        val paused=runtime!!.state.value.t;val afterStop=effects.size
        compose.runOnIdle {runtime!!.frame(80_000_000_000);owner.registry.currentState=Lifecycle.State.RESUMED
            runtime!!.dispatch(ExplorerEvent.Play);runtime!!.frame(80_000_000_000)}
        assertEquals(paused,runtime!!.state.value.t,0f);assertEquals(afterStop,effects.size)
        compose.runOnIdle {runtime!!.reduced(true)}
        assertFalse(runtime!!.state.value.playing)
        compose.mainClock.autoAdvance=true
    }

    @Test fun nativeGesturesKeepParentScrollAtUnitZoomAndPinchHasAnAccessibleAlternative() {
        val model=assets("bench");val scroll=androidx.compose.foundation.ScrollState(0)
        var runtime:ClaudeExplorerRuntime?=null;var frame:ClaudePreparedGuide?=null
        compose.setContent {MaterialTheme {
            Column(Modifier.width(360.dp).height(240.dp).verticalScroll(scroll)) {
                ClaudeExplorerHost(model,AnatomyTheme.LIGHT,content={r,f->runtime=r;frame=f})
            }
        }}
        compose.awaitOrDump("gesture host initial") {frame!=null}
        val node=compose.onNodeWithTag("claude-explorer-host-figure")
        node.performTouchInput {swipeUp()}
        compose.waitForIdle()
        assertTrue("Native parent scroll remains available at zoom 1",scroll.value>0)
        assertEquals(1f,runtime!!.state.value.zoom,0f)
        compose.runOnIdle {runBlocking {scroll.scrollTo(0)}}
        node.performTouchInput {
            val c=center
            down(0,c-Offset(25f,0f));down(1,c+Offset(25f,0f))
            updatePointerTo(0,c-Offset(70f,0f));updatePointerTo(1,c+Offset(70f,0f));move()
            up(0);up(1)
        }
        compose.awaitOrDump("pinch changes model zoom") {runtime!!.state.value.zoom>1f}
        compose.awaitOrDump("pinch frame prepared") {frame?.state==runtime?.state?.value}
        val reset=node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first {it.label=="Réinitialiser le zoom"}
        compose.runOnIdle {reset.action()}
        compose.awaitOrDump("accessible zoom reset") {runtime!!.state.value.zoom==1f && frame?.state==runtime?.state?.value}
        // A single verified batch also supports simultaneous pinch and pan; stale/cross-guide batches refuse.
        val before=runtime!!.state.value
        val b=frame!!.scene.scene.viewBox
        val viewport=AndroidSceneViewport.create(b.left,b.top,b.right,b.bottom,360f,270f)!!
        compose.runOnIdle {runtime!!.transform(frame!!,viewport,1.4f,180f,135f,20f,10f)}
        assertTrue(runtime!!.state.value.zoom>before.zoom)
        assertTrue(runtime!!.state.value.panX!=before.panX || runtime!!.state.value.panY!=before.panY)
        val after=runtime!!.state.value
        compose.runOnIdle {runtime!!.transform(frame!!,viewport,Float.NaN,0f,0f,0f,0f)}
        assertEquals(after,runtime!!.state.value)
    }

    @Test fun graphEntryLoadsOffMainAndRefusesThePreviousRequestsOwner() {
        var id by mutableStateOf("bench")
        val gate=CompletableDeferred<Unit>()
        val starts=java.util.concurrent.CopyOnWriteArrayList<String>()
        var result:ClaudeExplorerLoad=ClaudeExplorerLoad.Pending
        compose.setContent {
            val requested=id
            ClaudeExplorerEntry(requested,load={
                assertNotSame(Looper.getMainLooper(),Looper.myLooper())
                starts+=requested
                if(requested=="bench")gate.await()
                val model=ExerciseExplorer(Guides.of(requested)!!,ExerciseMotions.of(requested)!!,anatomy.taxonomy,anatomy.exercises)
                ClaudeExplorerHostRequest(model,anatomy.taxonomy,ClaudeCatalogSelectionPolicy(requested,anatomy.taxonomy,anatomy.exercises))
            }) {result=it}
        }
        compose.awaitOrDump("first request loader") {starts.contains("bench")}
        compose.runOnIdle {id="pushup"}
        compose.awaitOrDump("second request ready") {(result as? ClaudeExplorerLoad.Ready)?.assets?.explorer?.guide?.exerciseId=="pushup"}
        gate.complete(Unit)
        compose.waitForIdle()
        assertEquals("pushup",(result as ClaudeExplorerLoad.Ready).assets.explorer.guide.exerciseId)
    }

    @Test fun reducerFocusAndFittedMarkerFrameKeepTheSamePointUnderPinch():Unit=runBlocking {
        for(id in Guides.IDS) {
            val model=assets(id)
            val state=mutableStateOf(ExplorerState())
            val runtime=ClaudeExplorerRuntime(model.explorer,state,{})
            runtime.lifecycle(true)
            val first=prepareClaudeGuide(model.explorer,state.value,AnatomyTheme.LIGHT,model.referenceBounds,
                selectionAllowed=model.selectionAllowed)
            val viewport=ClaudeExplorerViewport.create(first,model.referenceBounds,480f,360f)!!
            val point=viewport.native.model(280f,140f)!!
            runtime.pinch(first,viewport.native,1.5f,280f,140f)
            val next=prepareClaudeGuide(model.explorer,state.value,AnatomyTheme.LIGHT,model.referenceBounds,
                selectionAllowed=model.selectionAllowed)
            val after=ClaudeExplorerViewport.create(next,model.referenceBounds,480f,360f)!!.native.screen(point.first,point.second)!!
            assertEquals("$id x",280f,after.first,.01f);assertEquals("$id y",140f,after.second,.01f)
            assertNull(ClaudeExplorerViewport.create(next,model.referenceBounds,Float.NaN,360f))
        }
    }

    @Test fun fullFrenchUnicodeFallbackAndCollisionPlacementHaveNoOverlapOrTruncation() {
        val viewport=AndroidSceneViewport.create(0f,0f,100f,100f,100f,100f)!!
        val labels=listOf(SceneLabel(Point(50f,50f),"Élévation — l’épaule",centered=true),
            SceneLabel(Point(50f,50f),"cœur, œil et stabilisateur",centered=true,movable=true),
            SceneLabel(Point(50f,50f),"12",centered=true,style=LabelStyle.BADGE),
            SceneLabel(Point(10f,10f),"Texte volontairement long à conserver intégralement : Français / English — l’apostrophe ’"))
        val places=placeClaudeLabels(labels,listOf(70 to 20,70 to 20,30 to 30,500 to 50),List(4){15f},viewport,100f,100f)
        val boxes=places.mapNotNull {it.bounds}
        boxes.forEach {a->assertTrue(a.left>=0 && a.top>=0 && a.right<=100 && a.bottom<=100)}
        boxes.forEachIndexed {i,a->boxes.drop(i+1).forEach {b->assertFalse(a.overlaps(b))}}
        assertNull(places[2].bounds);assertNull(places[3].bounds)
        // Real Compose font shaping/wrapping for characters not guaranteed to occur in each current guide.
        compose.setContent {MaterialTheme {CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
            androidx.compose.material3.Text(labels.last().text,modifier=Modifier.width(160.dp).testTag("unicode-fallback"))
        }}}
        compose.onNodeWithTag("unicode-fallback").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {get->
            val list=mutableListOf<androidx.compose.ui.text.TextLayoutResult>();assertTrue(get(list))
            assertEquals(labels.last().text,list.single().layoutInput.text.text);assertFalse(list.single().hasVisualOverflow)
        }
    }
}
