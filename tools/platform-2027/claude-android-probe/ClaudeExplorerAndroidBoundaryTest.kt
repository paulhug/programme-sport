package com.programmesport.adaptive

import com.programmesport.anatomy.Point
import com.programmesport.visual.explorer.ExplorerEvent
import org.junit.Assert.*
import org.junit.Test

class ClaudeExplorerAndroidBoundaryTest {
    @Test fun nativeBoundaryRejectsNonFiniteGeometryWithoutChangingValidCreativeEvents() {
        val good=ExplorerEvent.Pinch(1.1f,Point(100f,200f))
        assertSame(good,finiteNativeExplorerEvent(good))
        for(event in listOf(ExplorerEvent.Pinch(Float.NaN,Point(0f,0f)),
            ExplorerEvent.Pinch(0f,Point(0f,0f)),ExplorerEvent.Tap(Point(Float.POSITIVE_INFINITY,0f)),
            ExplorerEvent.Pan(Float.NaN,0f),ExplorerEvent.Scrub(Float.NaN),ExplorerEvent.Tick(-1f)))
            assertNull(finiteNativeExplorerEvent(event))
    }
}
