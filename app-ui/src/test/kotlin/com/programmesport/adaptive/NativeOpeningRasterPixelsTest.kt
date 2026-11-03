package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeOpeningRasterPixelsTest {
    private fun solid(value: Int) = NativeOpeningRasterPixels.inspect(1080, 2265) { _, _ -> value }
    @Test fun source8NeutralRendererAndSparseMarkerCannotCertifyRaster() {
        val sample = NativeOpeningRasterPixels.inspect(1080, 2265) { x, y ->
            if ((x - 540) * (x - 540) + (y - 1132) * (y - 1132) < 35 * 35) 0xff218679.toInt()
            else NativeOpeningRasterPixels.RENDERER_BACKGROUND
        }
        assertFalse(sample.visible)
        assertEquals(listOf(0, 0, 0, 0), sample.rasterByQuadrant)
    }
    @Test fun source8CalibratedUniformRasterIsAcceptedWithoutInventingTexture() {
        assertTrue(solid(NativeOpeningRasterPixels.CALIBRATED_RASTER).visible)
    }
    @Test fun anotherOpaqueUiColourIsNotEvidenceOfTheCalibratedRaster() {
        assertFalse(solid(0xffe0e0e0.toInt()).visible)
        assertFalse(solid(0xffff0000.toInt()).visible)
    }
    @Test fun missingQuadrantAndTransparentRasterRemainUnavailable() {
        assertFalse(NativeOpeningRasterPixels.inspect(1080, 2265) { x, y ->
            if (x < 540 && y < 1076) NativeOpeningRasterPixels.RENDERER_BACKGROUND else NativeOpeningRasterPixels.CALIBRATED_RASTER
        }.visible)
        assertFalse(solid(0x00f2efe9).visible)
    }
    @Test fun source8ShortNeutralReopenCannotBeAdmittedAsACompleteWindow() {
        val window = NativeRasterOpeningWindow()
        window.observe(114, 324, solid(NativeOpeningRasterPixels.RENDERER_BACKGROUND))
        window.observe(353, 525, solid(NativeOpeningRasterPixels.RENDERER_BACKGROUND))
        assertFalse(window.complete(525))
        assertFalse(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }
    @Test fun actualObservedWindowAndPixelCallbackBoundControlTheTwoStrictDeadlines() {
        val fast = NativeRasterOpeningWindow()
        fast.observe(20, 40, solid(NativeOpeningRasterPixels.RENDERER_BACKGROUND))
        fast.observe(250, 299, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        fast.observe(9750, 9760, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertFalse(fast.complete(9999)); assertTrue(fast.complete(10000))
        assertTrue(fast.visibleBeforeOneSecond()); assertTrue(fast.seenZoneBeforeThreeHundredMs())
        val slow = NativeRasterOpeningWindow()
        slow.observe(280, 300, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertTrue(slow.visibleBeforeOneSecond()); assertFalse(slow.seenZoneBeforeThreeHundredMs())
        val late = NativeRasterOpeningWindow()
        late.observe(990, 1000, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertFalse(late.visibleBeforeOneSecond())
    }
    @Test fun aFastFirstFrameAndElapsedTimeAloneCannotCertifyTenSecondsOfObservation() {
        val window = NativeRasterOpeningWindow()
        window.observe(100, 150, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertTrue(window.visibleBeforeOneSecond())
        assertFalse(window.complete(10_000))
        window.observe(9750, 9800, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertTrue(window.complete(10_000))
        val lateAttachment = NativeRasterOpeningWindow()
        lateAttachment.observe(2000, 2050, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        lateAttachment.observe(9750, 9800, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
        assertFalse(lateAttachment.complete(10_000))
    }
    @Test(expected = IllegalArgumentException::class) fun reversedPixelTimestampsAreRejected() {
        NativeRasterOpeningWindow().observe(100, 99, solid(NativeOpeningRasterPixels.CALIBRATED_RASTER))
    }
}
