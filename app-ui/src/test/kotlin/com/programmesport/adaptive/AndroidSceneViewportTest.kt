package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class AndroidSceneViewportTest {
    @Test fun letterboxZoomPanAndInverseShareOneFiniteTransform() {
        for (zoom in listOf(1f,2.5f,4f)) {
            val v=AndroidSceneViewport.create(-50f,10f,250f,610f,1080f,720f,zoom,20f,-30f)!!
            val pixel=v.screen(80f,320f)!!;val inverse=v.model(pixel.first,pixel.second)!!
            assertEquals(80f,inverse.first,.0001f);assertEquals(320f,inverse.second,.0001f)
            val delta=v.delta(24f,-48f)!!;assertEquals(24f/v.scale,delta.first,0f)
            assertNull(v.model(Float.NaN,0f));assertNull(v.screen(0f,Float.POSITIVE_INFINITY))
        }
        assertNull(AndroidSceneViewport.create(0f,0f,100f,100f,0f,100f))
        assertNull(AndroidSceneViewport.create(0f,0f,Float.POSITIVE_INFINITY,100f,100f,100f))
        assertNull(AndroidSceneViewport.create(0f,0f,100f,100f,100f,100f,panX=Float.NaN))
        assertNull(AndroidSceneViewport.create(0f,0f,100f,100f,100f,100f,zoom=5f))
    }
    @Test fun freshFrameBaselineDoesNotConsumeBackgroundElapsedTime() {
        val clock=ForegroundFrameClock()
        assertEquals(0f,clock.frame(1_000_000_000),0f)
        assertEquals(.016f,clock.frame(1_016_000_000),.00001f)
        clock.reset() // lifecycle STOP, playing pause, or reduced motion
        assertEquals(0f,clock.frame(90_000_000_000),0f)
        assertEquals(.016f,clock.frame(90_016_000_000),.00001f)
        assertEquals(0f,clock.frame(-1),0f)
        assertEquals(0f,clock.frame(91_000_000_000),0f)
    }
}
