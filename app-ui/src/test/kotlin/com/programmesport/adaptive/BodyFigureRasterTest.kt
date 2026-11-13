package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.ContentPack
import com.programmesport.anatomy.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyFigureRasterTest {
    @Test fun theStaticBodyKeepsItsPixelsAtActualSizeDensityAndFade() {
        val ink=0xff0c0810.toInt()
        val catalog=TodayAnatomy.shared.catalog
        val muscle=ContentPack.load().exercises.firstNotNullOf {catalog[it.id]?.muscles?.keys?.firstOrNull()}
        val selections=listOf(emptyList(),listOf(Highlight(muscle,role=HighlightRole.PRIMARY,intensity=.7f)),
            listOf(Highlight(muscle,role=HighlightRole.SELECTED,intensity=1f)))
        for(highlights in selections) {
            val figure=compileHolo(highlights)
            for(size in listOf(360 to 290,900 to 1000)) {
                val raster=requireNotNull(rasterBodyFigure(figure,size.first,size.second).bitmap)
                try {
                    assertEquals(Bitmap.DENSITY_NONE,raster.density)
                    for(density in listOf(160,480)) for(alpha in listOf(0,128,255)) {
                        val before=Bitmap.createBitmap(size.first,size.second,Bitmap.Config.ARGB_8888)
                        val after=Bitmap.createBitmap(size.first,size.second,Bitmap.Config.ARGB_8888)
                        try {
                            before.density=density;after.density=density
                            before.eraseColor(ink);after.eraseColor(ink)
                            val a=Canvas(before);val b=Canvas(after)
                            val sa=a.saveLayerAlpha(0f,0f,size.first.toFloat(),size.second.toFloat(),alpha)
                            val sb=b.saveLayerAlpha(0f,0f,size.first.toFloat(),size.second.toFloat(),alpha)
                            figure.draw(a,size.first.toFloat(),size.second.toFloat())
                            b.drawBitmap(raster,0f,0f,null)
                            a.restoreToCount(sa);b.restoreToCount(sb)
                            assertTrue("Body pixels changed size=$size density=$density alpha=$alpha highlights=$highlights",before.sameAs(after))
                        } finally {before.recycle();after.recycle()}
                    }
                } finally {raster.recycle()}
            }
        }
    }

    @Test fun anOversizedBodyKeepsVectorReplayWithoutAllocatingAnUnboundedRaster() {
        val figure=compileHolo(emptyList())
        assertNull(rasterBodyFigure(figure,4096,1025).bitmap)
    }
}
