package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapQuerySafetyTest {
    @Test fun aReadyMapCallbackWithoutAnActualSurfaceFrameCannotAdmitNativeQueries() {
        val safety = NativeMapQuerySafety(); val view = Any(); val surface = Any()
        assertFalse(safety.allows(view, surface, true))
        safety.frame(view, null)
        assertFalse(safety.allows(view, surface, true))
        safety.frame(view, surface)
        assertTrue(safety.allows(view, surface, true))
    }
    @Test fun aFrameFromAnotherViewOrAReplacedSurfaceCannotAuthorizeThisRenderer() {
        val safety = NativeMapQuerySafety(); val view = Any(); val oldSurface = Any(); val nextSurface = Any()
        safety.frame(view, oldSurface)
        assertFalse(safety.allows(Any(), oldSurface, true))
        assertFalse(safety.allows(view, nextSurface, true))
        assertFalse(safety.allows(view, null, true))
        safety.frame(view, nextSurface)
        assertTrue(safety.allows(view, nextSurface, true))
    }
    @Test fun pauseDetachStyleReloadAndRetirementRequireANewFrameEvenWhenTheSurfaceIsReused() {
        val safety = NativeMapQuerySafety(); val view = Any(); val surface = Any()
        safety.frame(view, surface)
        assertFalse(safety.allows(view, surface, false))
        safety.invalidate()
        assertFalse(safety.allows(view, surface, true))
        safety.frame(view, surface)
        assertTrue(safety.allows(view, surface, true))
        safety.invalidate()
        assertFalse(safety.allows(view, surface, true))
    }
    @Test fun aQueuedFrameCannotReauthorizeTheSameSurfaceAfterItsLifecycleOrStyleWasInvalidated() {
        val safety = NativeMapQuerySafety(); val view = Any(); val surface = Any()
        val beforePause = safety.generation()
        safety.frame(view, surface, beforePause)
        assertTrue(safety.allows(view, surface, true))
        safety.invalidate()
        safety.frame(view, surface, beforePause)
        assertFalse(safety.allows(view, surface, true))
        val afterResume = safety.generation()
        safety.frame(view, surface, afterResume)
        assertTrue(safety.allows(view, surface, true))
        safety.invalidate()
        safety.frame(view, surface, afterResume)
        assertFalse(safety.allows(view, surface, true))
    }

}
