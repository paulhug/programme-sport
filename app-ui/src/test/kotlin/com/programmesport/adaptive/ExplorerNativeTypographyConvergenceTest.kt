package com.programmesport.adaptive

import android.graphics.Paint
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.AnatomyTheme
import kotlinx.coroutines.runBlocking
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.explorer.ExerciseExplorer
import com.programmesport.visual.explorer.ExplorerState
import com.programmesport.visual.guide.Guides
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Measures the actual host's private native paints. Does not impose a new typography policy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExplorerNativeTypographyConvergenceTest {
    @Test fun actualNativeLabelMetricsAreFiniteAndTheirPhoneScaleIsReportedToClaude() {
        val anatomy=AnatomyV2.default
        val native=Class.forName("com.programmesport.adaptive.NativeLabels")
        val companion=native.getDeclaredField("Companion").apply { isAccessible=true }.get(null)
        val compile=companion.javaClass.declaredMethods.single { it.name=="compile" }.apply { isAccessible=true }
        val items=native.getDeclaredField("items").apply { isAccessible=true }
        for(id in Guides.IDS) {
            val ex=ExerciseExplorer(Guides.of(id)!!,ExerciseMotions.of(id)!!,anatomy.taxonomy,anatomy.exercises)
            val state=ExplorerState();val frameStarted=System.nanoTime();val frame=ex.prepareFrame()
            val frameNanos=System.nanoTime()-frameStarted
            val replayStarted=System.nanoTime()
            val prepared=runBlocking { prepareClaudeGuide(ex,state,AnatomyTheme.LIGHT,frame) }
            val labels=compile.invoke(companion,prepared.scene.scene.labels,frame,false)
            println("CONVERGENCE_ROBOLECTRIC actual_preparation_guide=$id frame_ms="+frameNanos/1_000_000.0+" native_replay_and_labels_ms="+(System.nanoTime()-replayStarted)/1_000_000.0)
            @Suppress("UNCHECKED_CAST")
            val paints=(items.get(labels) as List<Triple<String,Any,List<Paint>>>).flatMap { it.third }
            assertTrue(paints.isNotEmpty())
            assertTrue(paints.all { it.textSize.isFinite() && it.textSize>0 && it.fontMetrics.ascent.isFinite() && it.fontMetrics.descent.isFinite() })
            for(width in listOf(240f,560f)) {
                val bounds=ex.viewport(state)
                val viewport=AndroidSceneViewport.create(bounds.left,bounds.top,bounds.right,bounds.bottom,width,width*.75f)!!
                val pixels=paints.map { it.textSize*viewport.scale }
                println("CONVERGENCE_ROBOLECTRIC native_annotation_guide=$id canvas_width_dp=$width nominal_text_dp_min=${pixels.min()} max=${pixels.max()}")
            }
        }
    }
}
