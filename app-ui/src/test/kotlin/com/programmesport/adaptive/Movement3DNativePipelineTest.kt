package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.rig3d.*
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual NativeDrawOps/Android Canvas on CPU Skia. No GPU, Galaxy or biomechanics claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Movement3DNativePipelineTest {
    @Test fun allAdmittedGuidesViewsThemesPhasesAndFaultsCompileAndPaintWithBoundedFrames() {
        val output=File("build/reports/experience-2027-native").apply {mkdirs()}
        val timings=mutableListOf<Triple<Double,Double,Double>>()
        val grid=Bitmap.createBitmap(Motions3D.ALL.size*240,2*220,Bitmap.Config.ARGB_8888)
        val gridCanvas=Canvas(grid)
        try {
            for((themeIndex,theme) in AnatomyTheme.entries.withIndex()) {
                val figure=Figure3D(theme)
                for((index,motion) in Motions3D.ALL.withIndex()) {
                    var paintedGuide=false
                    val cases=NamedView.entries.flatMap {view->listOf(0f,.5f,1f).map {Triple(view,it,null as Fault3?)}} +
                        motion.faults.map {fault->com.programmesport.visual.rig3d.FaultStudies.of(motion,fault).let {Triple(it.view,it.phase,fault)}}
                    for((view,phase,fault) in cases) {
                        val before=System.nanoTime()
                        val study=fault?.let {com.programmesport.visual.rig3d.FaultStudies.of(motion,it)}
                        val reading=study?.readingKey?.let {key->com.programmesport.visual.rig3d.Readings3D.of(motion,phase,fault).firstOrNull {it.key==key}}
                        val selectedText=reading?.takeIf {it.key !in setOf("elbow","knee")}?.let {"${it.valueFr} · ${it.labelFr.lowercase()}"}
                        val scene=figure.render(motion,phase,view.view,Figure3D.Options(fault=fault,
                            ghost=0f.takeIf {phase>0 && fault==null},guideGhost=fault!=null,
                            selected=reading?.joint,selectedText=selectedText,
                            muscles=if(fault==null) Muscles3D.roles(motion.exerciseId) else emptyMap()))
                        val rendered=System.nanoTime()
                        val ops=NativeDrawOps.compile(listOf(scene.ops),listOf(0f to 0f),scene.viewBox)
                        val compiled=System.nanoTime()
                        val bitmap=Bitmap.createBitmap(240,220,Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(scene.background.value.toInt())
                            ops.draw(Canvas(bitmap),240f,220f)
                            val drawn=System.nanoTime()
                            var different=0
                            for(y in 0 until 220 step 4)for(x in 0 until 240 step 4)
                                if(bitmap.getPixel(x,y)!=scene.background.value.toInt())different++
                            assertTrue("${motion.exerciseId} $theme $view $phase $fault",different>20)
                            assertTrue(scene.descriptionFr.isNotBlank())
                            timings+=Triple((rendered-before)/1e6,(compiled-rendered)/1e6,(drawn-compiled)/1e6)
                            if(!paintedGuide && phase==.5f && fault==null) {
                                gridCanvas.drawBitmap(bitmap,index*240f,themeIndex*220f,null);paintedGuide=true
                            }
                        } finally {bitmap.recycle()}
                    }
                }
            }
            File(output,"admitted-guides-native-skia.png").outputStream().use {grid.compress(Bitmap.CompressFormat.PNG,100,it)}
            fun percentile(values:List<Double>,p:Double)=values.sorted()[(p*(values.size-1)).toInt()]
            File(output,"pipeline.json").writeText(buildJsonObject {
                put("runtime","Robolectric SDK34 Android Canvas CPU Skia; synthetic; not GPU/Galaxy")
                put("method","one pass, cache warm-up included; timings descriptive, no device budget guarantee")
                put("frames",timings.size);put("guides",Motions3D.ALL.size)
                put("sceneP50Ms",percentile(timings.map {it.first},.5));put("sceneP95Ms",percentile(timings.map {it.first},.95))
                put("compileP50Ms",percentile(timings.map {it.second},.5));put("compileP95Ms",percentile(timings.map {it.second},.95))
                put("drawP50Ms",percentile(timings.map {it.third},.5));put("drawP95Ms",percentile(timings.map {it.third},.95))
                put("pixelsObserved",true)
            }.toString())
        } finally {grid.recycle()}
    }

    @Test fun muscleLayerUsesTheNativePainterAndCanBeRemovedWithoutChangingTheGuide() {
        var visibleScenes=0
        var paintedScenes=0
        var restoredScenes=0
        for(theme in AnatomyTheme.entries)for(motion in Motions3D.ALL)for(view in NamedView.entries) {
            val figure=Figure3D(theme)
            val roles=Muscles3D.roles(motion.exerciseId)
            assertTrue("Catalogue des muscles ${motion.exerciseId}",roles.isNotEmpty())
            val base=figure.render(motion,.6f,view.view)
            val shown=figure.render(motion,.6f,view.view,Figure3D.Options(muscles=roles))
            val cleared=figure.render(motion,.6f,view.view)
            assertEquals(base.viewBox,shown.viewBox)
            assertEquals(base.joints,shown.joints)
            assertEquals(base.viewBox,cleared.viewBox)
            assertEquals(base.joints,cleared.joints)
            assertEquals(base.background,cleared.background)
            assertTrue(cleared.muscles.isEmpty())
            val a=Bitmap.createBitmap(360,330,Bitmap.Config.ARGB_8888)
            val b=Bitmap.createBitmap(360,330,Bitmap.Config.ARGB_8888)
            val c=Bitmap.createBitmap(360,330,Bitmap.Config.ARGB_8888)
            try {
                for((scene,bitmap) in listOf(base to a,shown to b,cleared to c)) {
                    bitmap.eraseColor(scene.background.value.toInt())
                    NativeDrawOps.compile(listOf(scene.ops),listOf(0f to 0f),scene.viewBox)
                        .draw(Canvas(bitmap),360f,330f)
                }
                // VectorPath intentionally has identity equality. Verify the rendered guide,
                // including every pixel, rather than comparing newly allocated path objects.
                assertTrue("Retrait exact des muscles ${motion.exerciseId} $theme $view",a.sameAs(c))
                restoredScenes++
                if(shown.muscles.isEmpty())continue
                visibleScenes++
                var changed=0
                for(y in 0 until 330 step 2)for(x in 0 until 360 step 2)if(a.getPixel(x,y)!=b.getPixel(x,y))changed++
                if(changed>8)paintedScenes++
            } finally {a.recycle();b.recycle();c.recycle()}
        }
        assertTrue("Zones orientées vers la caméra",visibleScenes>=10)
        assertEquals("Chaque scène avec zones visibles doit changer les pixels Android",visibleScenes,paintedScenes)
        assertEquals(AnatomyTheme.entries.size*Motions3D.ALL.size*NamedView.entries.size,restoredScenes)
        val output=File("build/reports/experience-2027-native").apply {mkdirs()}
        File(output,"muscle-layer.json").writeText(buildJsonObject {
            put("runtime","Robolectric SDK34 Android Canvas CPU Skia; synthetic; not GPU/Galaxy")
            put("restoredScenes",restoredScenes);put("visibleScenes",visibleScenes);put("paintedScenes",paintedScenes)
            put("everyRestoredPixelIdentical",true)
        }.toString())
    }
}
