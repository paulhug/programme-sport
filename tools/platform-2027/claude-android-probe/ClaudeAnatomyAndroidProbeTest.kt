package com.programmesport.adaptive

import android.graphics.*
import com.programmesport.anatomy.*
import com.programmesport.visual.*
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.explorer.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Integration experiment only, never part of the shipped Work source. Full DrawOp contract,
 * native Android Canvas/Skia replay under Robolectric. Does not measure Galaxy GPU/frame pacing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeAnatomyAndroidProbeTest {
    @Test fun atlasResourcesAndEveryNeutralDrawOperationWorkWithAndroidNativeCanvas() {
        val taxonomy=AnatomyTaxonomy(AnatomyCatalogV2.structures)
        val at=System.nanoTime();val atlas=AnatomyAtlas2027.load(taxonomy)
        val loadMs=(System.nanoTime()-at)/1_000_000.0
        val renderer=AnatomyRenderer2027(taxonomy,atlas)
        val output=File("build/reports/platform-2027/claude-android-canvas.txt");output.parentFile.mkdirs()
        output.writeText("Claude ${System.getProperty("claudeProbeSha", "UNSPECIFIED")}, native Android Canvas/Skia under Robolectric SDK34; not Galaxy/GPU. Atlas load: $loadMs ms\n")
        for(view in BodyView.entries) for(mode in AnatomyLayerMode.entries) for(theme in AnatomyTheme.entries) {
            val scene=renderer.render(view,mode,theme)
            assertTrue(scene.contentDescriptionFr.isNotBlank())
            val bitmap=Bitmap.createBitmap(400,1000,Bitmap.Config.ARGB_8888)
            try {
                val canvas=Canvas(bitmap);val start=System.nanoTime();val replay=scene.ops.map(NativeClaudeCanvas::compile)
                val prepareMs=(System.nanoTime()-start)/1_000_000.0
                repeat(3) {canvas.drawColor(scene.background.value.toInt());replay.forEach { it(canvas) }}
                val frame=System.nanoTime()
                repeat(5) {canvas.drawColor(scene.background.value.toInt());replay.forEach { it(canvas) }}
                val replayMs=(System.nanoTime()-frame)/5_000_000.0
                assertTrue((100..900 step 100).any { y -> bitmap.getPixel(200,y)!=scene.background.value.toInt() })
                output.appendText("$view/$mode/$theme: ${scene.ops.size} ops, prepare $prepareMs ms, cached replay $replayMs ms\n")
            } finally {bitmap.recycle()}
        }
    }
    @Test fun exerciseAndGuideResourcesReplayOnAndroidAndRolePaintGapIsMeasured() {
        val anatomy=AnatomyV2.default
        val visual=ExerciseVisual2027(anatomy.taxonomy,anatomy.exercises)
        val output=File("build/reports/platform-2027/claude-exercise-canvas.txt");output.parentFile.mkdirs()
        output.writeText("Claude ${System.getProperty("claudeProbeSha", "UNSPECIFIED")}; geometry only; labels/Compose/Galaxy NOT measured.\n")
        fun replay(scene:ExerciseScene,label:String) {
            assertTrue(scene.synthetic);assertTrue(scene.contentDescriptionFr.isNotBlank())
            val bitmap=Bitmap.createBitmap(640,480,Bitmap.Config.ARGB_8888)
            try {
                val canvas=Canvas(bitmap);val commands=scene.ops.map(NativeClaudeCanvas::compile);val box=scene.viewBox
                val scale=minOf(640f/box.width,480f/box.height)
                fun paint() {
                    canvas.drawColor(scene.background.value.toInt());canvas.save()
                    canvas.translate((640-box.width*scale)/2,(480-box.height*scale)/2)
                    canvas.scale(scale,scale);canvas.translate(-box.left,-box.top)
                    commands.forEach { it(canvas) };canvas.restore()
                }
                repeat(3) { paint() };val started=System.nanoTime();repeat(5) { paint() }
                val ms=(System.nanoTime()-started)/5_000_000.0
                assertTrue((10 until 630 step 20).any { x -> (10 until 470 step 20).any { y -> bitmap.getPixel(x,y)!=scene.background.value.toInt() } })
                output.appendText("$label: ${scene.ops.size} ops, cached geometry replay $ms ms\n")
            } finally { bitmap.recycle() }
        }
        for(motion in ExerciseMotions.ALL) for(theme in AnatomyTheme.entries) for(at in listOf(0f,.5f,1f))
            replay(visual.render(motion,theme,VisualOptions(focusPhase=at,ghostPhases=emptyList())),"${motion.exerciseId}/$theme/$at")
        val supported=ExerciseMotions.ALL.mapNotNull { motion -> Guides.of(motion.exerciseId)?.let { motion to it } }
        val updated=!System.getProperty("claudeProbeSha").startsWith("a635464")
        if(updated)assertEquals(5,supported.size)
        // VectorPath itself has identity equality: compare commands and paint values instead.
        fun signature(ops:List<DrawOp>):List<Any> = ops.map { op -> when(op) {
            is DrawOp.FillPath -> listOf("fill",op.path.commands,op.fill,op.alpha,op.clip?.commands)
            is DrawOp.StrokePath -> listOf("stroke",op.path.commands,op.color,op.width,op.alpha,op.clip?.commands,op.dash)
            is DrawOp.Glow -> listOf("glow",op.path.commands,op.color,op.radius,op.alpha)
            is DrawOp.GroundShadow -> listOf("shadow",op.cx,op.cy,op.rx,op.ry,op.color,op.alpha)
        } }
        for((motion,guide) in supported) {
            val explorer=ExerciseExplorer(guide,motion,anatomy.taxonomy,anatomy.exercises)
            for(theme in AnatomyTheme.entries) for(setup in listOf(false,true)) {
                val state=explorer.reduce(ExplorerState(),ExplorerEvent.ShowSetup(setup)).first
                replay(explorer.scene(state,theme).scene,"${motion.exerciseId}-guide/$theme/setup=$setup")
            }
            val state=ExplorerState()
            val filtered=explorer.reduce(state,ExplorerEvent.ToggleRole(MuscleRole.PRIMARY)).first
            val changesPaint=signature(explorer.scene(state).scene.ops)!=signature(explorer.scene(filtered).scene.ops)
            output.appendText("${motion.exerciseId}: Role PRIMARY changes painted geometry: $changesPaint.\n")
            if(updated)assertTrue(changesPaint)
            val playing=explorer.reduce(state,ExplorerEvent.Play).first
            output.appendText("${motion.exerciseId}: stopped ${explorer.scene(state).scene.ops.size} ops; playing ${explorer.scene(playing).scene.ops.size} ops (ghost/detail differences).\n")
            val reduced=explorer.reduce(state,ExplorerEvent.ReducedMotion(true)).first
            assertFalse(explorer.reduce(reduced,ExplorerEvent.Play).first.playing)
        }

    }

}
