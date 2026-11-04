package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapCameraPresentationTest {
    @Test fun initialTargetAndLayoutFitDoNotAnimateBeforeTheFirstRealCompleteStyledFrame() {
        val camera=NativeMapCameraPresentation()
        assertFalse(camera.animate(motion=true)) // Initial target, no earlier visible geography.
        camera.frame(styleReady=false,complete=true) // A frame from before the admitted style is insufficient.
        assertFalse(camera.animate(motion=true))
        camera.frame(styleReady=true,complete=false) // Layout/tiles can still refine the initial camera.
        assertFalse(camera.animate(motion=true))
        camera.frame(styleReady=true,complete=true)
        assertTrue(camera.animate(motion=true)) // Subsequent user recenter/resize commands keep motion.
    }

    @Test fun reducedMotionAndNewViewLifetimesNeverInheritAnInitialAnimation() {
        val old=NativeMapCameraPresentation()
        old.frame(styleReady=true,complete=true)
        assertTrue(old.animate(motion=true))
        assertFalse(old.animate(motion=false))
        assertFalse(NativeMapCameraPresentation().animate(motion=true))
    }

    @Test fun styleRefreshDoesNotTurnALaterUserCameraCommandBackIntoAnInitialJump() {
        val camera=NativeMapCameraPresentation()
        camera.frame(styleReady=true,complete=true)
        camera.frame(styleReady=false,complete=false)
        assertTrue(camera.animate(motion=true))
        assertFalse(camera.animate(motion=false))
    }
}
