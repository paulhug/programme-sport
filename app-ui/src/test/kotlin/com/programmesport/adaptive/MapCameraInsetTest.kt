package com.programmesport.adaptive

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure camera inset. Zero padding must reproduce the unpadded view center and the full frame. */
class MapCameraInsetTest {
    @Test fun zeroPaddingIgnoresGeometryAndKeepsTheViewCenter() {
        val inset = coveredMapInset(1080, 1920, 12, 340, 800, 600, 0, 0, 0, 0)
        assertEquals(MapContentInset(), inset)
        assertEquals(800 / 2.0, inset.focalX(800), 0.0)
        assertEquals(600 / 2.0, inset.focalY(600), 0.0)
        assertEquals(800, inset.usableWidth(800))
        assertEquals(600, inset.usableHeight(600))
    }

    @Test fun paddingThatDoesNotReachTheMapLeavesTheCameraUnmoved() {
        val inset = coveredMapInset(
            ancestorWidth = 1000, ancestorHeight = 2000,
            childX = 0, childY = 100, childWidth = 1000, childHeight = 400,
            padLeft = 0, padTop = 0, padRight = 0, padBottom = 200,
        )
        assertEquals(MapContentInset(), inset)
    }

    @Test fun bottomPaddingCoversOnlyTheOverlapWithTheMap() {
        val inset = coveredMapInset(
            ancestorWidth = 1000, ancestorHeight = 2000,
            childX = 0, childY = 400, childWidth = 1000, childHeight = 800,
            padLeft = 0, padTop = 0, padRight = 0, padBottom = 900,
        )
        assertEquals(MapContentInset(bottom = 100), inset)
        assertEquals(1000 / 2.0, inset.focalX(1000), 0.0)
        assertEquals((800 - 100) / 2.0, inset.focalY(800), 0.0)
        assertEquals(1000, inset.usableWidth(1000))
        assertEquals(700, inset.usableHeight(800))
    }

    @Test fun aFullBleedMapReceivesTheAncestorPaddingUnchanged() {
        val inset = coveredMapInset(400, 800, 0, 0, 400, 800, 8, 16, 8, 120)
        assertEquals(MapContentInset(8, 16, 8, 120), inset)
        assertEquals((400 + 8 - 8) / 2.0, inset.focalX(400), 0.0)
        assertEquals((800 + 16 - 120) / 2.0, inset.focalY(800), 0.0)
    }

    @Test fun paddingCannotExceedTheChild() {
        val inset = coveredMapInset(200, 200, 0, 0, 200, 200, 0, 0, 0, 500)
        assertEquals(MapContentInset(bottom = 200), inset)
        assertEquals(0, inset.usableHeight(200))
    }
}
