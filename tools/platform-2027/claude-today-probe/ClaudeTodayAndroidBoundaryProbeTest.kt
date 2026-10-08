package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.anatomy.*
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual new Claude NativeDrawOps in an isolated main-source overlay; no UI/GPU certification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeTodayAndroidBoundaryProbeTest {
    @Test fun newNativeDrawOpsReplaysFrontAndBackOnBothThemesWithoutRebuildingPathsPerDraw() {
        val anatomy=AnatomyV2.default
        val renderer=AnatomyRenderer2027(anatomy.taxonomy,AnatomyAtlas2027.load(anatomy.taxonomy))
        val highlights=anatomy.exercises["bench"]!!.muscles.map { (id,role) ->
            Highlight(id,role=when(role) {MuscleRole.PRIMARY->HighlightRole.PRIMARY;MuscleRole.SECONDARY->HighlightRole.SECONDARY;MuscleRole.STABILIZER->HighlightRole.STABILIZER}) }
        val rows=AnatomyTheme.entries.map { theme ->
            val scenes=BodyView.entries.map {renderer.render(it,AnatomyLayerMode.MUSCLES,theme,highlights,AnatomyDetail.LIGHT)}
            val box=scenes.first().viewBox;val start=System.nanoTime()
            val compiled=NativeDrawOps.compile(scenes.map {it.ops},listOf(0f to 0f,420f to 0f),Bounds(0f,0f,420f+box.width,box.height))
            val compileMs=(System.nanoTime()-start)/1e6
            val bitmap=Bitmap.createBitmap(360,438,Bitmap.Config.ARGB_8888)
            try {
                val canvas=Canvas(bitmap)
                fun replay():Double {bitmap.eraseColor(0);val at=System.nanoTime();compiled.draw(canvas,360f,438f);return (System.nanoTime()-at)/1e6}
                val first=replay();repeat(2) {replay()};val warm=(0..2).map {replay()}
                assertTrue((0 until 360 step 10).any {x->(0 until 438 step 10).any {y->bitmap.getPixel(x,y)!=0}})
                assertEquals(0,canvas.saveCount-1)
                buildJsonObject {put("theme",theme.name);put("ops",scenes.sumOf {it.ops.size});put("compileMs",compileMs)
                    put("bitmapBytes",bitmap.allocationByteCount);put("firstReplayMs",first);put("warmReplayMs",JsonArray(warm.map(::JsonPrimitive)))}
            } finally {bitmap.recycle()}
        }
        val output=buildJsonObject {put("claude",System.getProperty("claudeProbeSha"));put("scope","Exact NativeDrawOps, Canvas CPU/Skia Robolectric SDK34, finite generated atlas scenes, NOT full Today UI/Galaxy or a non-finite input guard test")
            put("scenes",JsonArray(rows))}
        File("build/reports/platform-2027-lot3/today-native.json").apply {parentFile.mkdirs();writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),output))}
    }
}
