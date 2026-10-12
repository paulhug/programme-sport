package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.anatomy.*
import com.programmesport.visual.*
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.explorer.*
import java.io.File
import java.lang.management.ManagementFactory
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeRendererBudgetTest {
    private fun alloc(): Long {val b=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return 0
        if(!b.isThreadAllocatedMemorySupported)return 0;b.isThreadAllocatedMemoryEnabled=true
        return b.getThreadAllocatedBytes(Thread.currentThread().id).coerceAtLeast(0)}
    private fun measure(block:()->Unit):JsonObject {val a=alloc();val t=System.nanoTime();block();return buildJsonObject {put("ms",(System.nanoTime()-t)/1e6);put("jvmThreadAllocatedBytesApprox",alloc()-a)}}
    @Test fun measureNativeReplayCompilationSceneAllocationAndCreativeStateVariants() {
        val rows=mutableListOf<JsonObject>();lateinit var anatomy:AnatomyV2
        val cold=measure {anatomy=AnatomyV2.default};val warm=measure {assertSame(anatomy,AnatomyV2.default)}
        val atlasColdStart=System.nanoTime();val atlas=AnatomyAtlas2027.load(anatomy.taxonomy);val atlasMs=(System.nanoTime()-atlasColdStart)/1e6
        val body=AnatomyRenderer2027(anatomy.taxonomy,atlas);val visual=ExerciseVisual2027(anatomy.taxonomy,anatomy.exercises)
        fun sample(label:String,width:Int,height:Int,zoom:Float=1f,build:()->Triple<List<DrawOp>,Argb,FloatArray>) {
            lateinit var scene:Triple<List<DrawOp>,Argb,FloatArray>
            val generation=measure {scene=build()};val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
            try {
                val canvas=Canvas(bitmap);var commands=emptyList<(Canvas)->Unit>()
                val compile=measure {commands=scene.first.map(NativeClaudeCanvas::compile)}
                val box=scene.third;val scale=minOf(width/box[2],height/box[3])
                fun paint() {canvas.drawColor(scene.second.value.toInt());canvas.save();canvas.translate(width/2f,height/2f)
                    canvas.scale(scale*zoom,scale*zoom);canvas.translate(-box[0]-box[2]/2,-box[1]-box[3]/2)
                    commands.forEach {it(canvas)};canvas.restore()}
                val first=measure(::paint);repeat(2) {paint()};val samples=(0..2).map {measure(::paint)}
                assertTrue((10 until width step 20).any {x->(10 until height step 20).any {y->bitmap.getPixel(x,y)!=scene.second.value.toInt()}})
                // A changing scene still allocates; compare to generation above, not to a cached static frame.
                val sceneWarm=(0..2).map {measure {build()}}
                rows+=buildJsonObject {put("scene",label);put("zoom",zoom);put("ops",scene.first.size);put("bitmapBytes",bitmap.allocationByteCount)
                    put("generate",generation);put("compile",compile);put("firstReplay",first);put("warmReplay",JsonArray(samples));put("warmSceneGeneration",JsonArray(sceneWarm))}
            } finally {bitmap.recycle()}
        }
        for(view in BodyView.entries)for(layer in AnatomyLayerMode.entries)for(theme in AnatomyTheme.entries)for(detail in AnatomyDetail.entries) {
            sample("atlas/$view/$layer/$theme/$detail",400,1000) {val s=body.render(view,layer,theme,detail=detail);Triple(s.ops,s.background,floatArrayOf(0f,0f,400f,1000f))}
        }
        for(motion in ExerciseMotions.ALL)for(theme in AnatomyTheme.entries)for(phase in listOf(0f,.5f,1f))for(detail in listOf(false,true)) {
            sample("exercise/${motion.exerciseId}/$theme/$phase/detail=$detail",640,480) {
                val s=visual.render(motion,theme,VisualOptions(focusPhase=phase,ghostPhases=emptyList(),fibers=detail,innerEdges=detail))
                Triple(s.ops,s.background,floatArrayOf(s.viewBox.left,s.viewBox.top,s.viewBox.width,s.viewBox.height))}
        }
        for(motion in ExerciseMotions.ALL)for(theme in AnatomyTheme.entries) {
            val explorer=ExerciseExplorer(requireNotNull(Guides.of(motion.exerciseId)),motion,anatomy.taxonomy,anatomy.exercises)
            val initial=ExplorerState();val playing=explorer.reduce(initial,ExplorerEvent.Play).first
            val reduced=explorer.reduce(playing,ExplorerEvent.ReducedMotion(true)).first
            assertFalse(reduced.playing);assertEquals(reduced,explorer.reduce(reduced,ExplorerEvent.Tick(.5f)).first)
            val zoom=explorer.reduce(initial,ExplorerEvent.Pinch(1.7f,Point(100f,200f))).first
            val layer=explorer.reduce(initial,ExplorerEvent.ToggleLayer(Layer.MUSCLES)).first
            for((label,state) in listOf("initial" to initial,"playing" to playing,"reduced" to reduced,"zoom" to zoom,"layer" to layer))
                sample("guide/${motion.exerciseId}/$theme/$label",640,480,state.zoom) {val s=explorer.scene(state,theme).scene;Triple(s.ops,s.background,floatArrayOf(s.viewBox.left,s.viewBox.top,s.viewBox.width,s.viewBox.height))}
            for(bad in listOf(ExplorerEvent.Pinch(Float.NaN,Point(0f,0f)),ExplorerEvent.Pan(Float.POSITIVE_INFINITY,0f),ExplorerEvent.DoubleTap(Point(0f,Float.NaN)),ExplorerEvent.ScrubStart(Float.NaN))) {
                assertNull(finiteNativeExplorerEvent(bad));assertEquals(initial,explorer.reduce(initial,bad).first)
            }
        }
        val output=buildJsonObject {put("claude",System.getProperty("claudeProbeSha"));put("runtime","Android Canvas CPU/Skia under Robolectric SDK34/JVM; NOT ART/Galaxy GPU")
            put("limits","Three descriptive warm samples; bitmap allocation exact, JVM deltas approximate. Native Path/Paint/shader retention, text, labels, Compose, frame pacing and process death unmeasured.")
            put("anatomyDefaultCold",cold);put("anatomyDefaultWarm",warm);put("atlasSeparateLoadMs",atlasMs);put("scenes",JsonArray(rows))}
        File("build/reports/platform-2027-lot3/renderer-budget.json").apply {parentFile.mkdirs();writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),output))}
    }
}
