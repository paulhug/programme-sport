package com.programmesport.adaptive

import java.security.MessageDigest
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test

class NativeOpeningRasterPixelsTest {
    @Test fun openingViewportMatchesTheRealSingleOriginFitAndRejectsOtherViews() {
        fun matches(latitude: Double? = 45.0, longitude: Double? = 6.000000000000028,
            zoom: Double = 15.0, bearing: Double = 0.0, tilt: Double = 0.0, osm: Boolean = true) =
            NativeOpeningRasterPixels.matchesOpeningViewport(latitude, longitude, zoom, bearing, tilt, osm)
        // Actual source12 camera before AND after PixelCopy; the old 14 oracle
        // rejected every detailed raster even though NativeRouteMap.fit chose 15.
        assertTrue(matches())
        assertTrue(matches(bearing = 360.0))
        assertFalse(matches(zoom = 14.0))
        assertFalse(matches(zoom = 15.02))
        assertFalse(matches(latitude = null))
        assertFalse(matches(longitude = null))
        assertFalse(matches(latitude = 45.00002))
        assertFalse(matches(longitude = 6.00002))
        assertFalse(matches(bearing = 0.02))
        assertFalse(matches(tilt = 0.02))
        assertFalse(matches(osm = false))
        assertFalse(matches(zoom = Double.NaN))
    }

    private fun solid(value: Int) = NativeOpeningRasterPixels.inspect(160, 335) { _, _ -> value }
    private fun textured() = NativeOpeningRasterPixels.inspect(160, 335) { x, y ->
        if ((x + y) % 2 == 0) 0xffd6dda3.toInt() else 0xff9ebf89.toInt()
    }

    private data class Fixture(
        val session: String, val phase: String, val file: String, val sha: String,
        val expected: Boolean, val requestMs: Long, val callbackMs: Long,
    )
    private fun fixtures(): List<Fixture> = javaClass.getResourceAsStream("/cw069-opening-pixels/manifest.tsv")!!
        .bufferedReader().use { it.readLines().drop(1).map { line ->
            val v = line.split('\t')
            Fixture(v[0], v[1], v[2], v[3], v[4].toBooleanStrict(), v[5].toLong(), v[6].toLong())
        } }
    private fun inspectOriginal(sha: String): NativeOpeningRasterPixels.Sample {
        val bytes = javaClass.getResourceAsStream("/cw069-opening-pixels/$sha.png")!!.use { it.readBytes() }
        assertEquals(sha, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        val image = ImageIO.read(bytes.inputStream())
        return NativeOpeningRasterPixels.inspect(image.width, image.height, image::getRGB)
    }

    @Test fun allFiftyOriginalCapturesMatchTheirReviewedRasterState() {
        val cases = fixtures()
        assertEquals(50, cases.size)
        assertEquals(46, cases.count { it.session == "d20-s21-source11" })
        assertEquals(4, cases.count { it.session == "d20-s21-aa3e-session2" })
        assertEquals(38, cases.count { it.expected })
        val samples = cases.map { it.sha }.distinct().associateWith(::inspectOriginal)
        assertEquals(10, samples.size)
        cases.forEach { case ->
            assertEquals("${case.session}/${case.phase}/${case.file}", case.expected, samples.getValue(case.sha).visible)
        }
        val blank = samples.getValue("846009d71321813b3a247b3c7fd16c81d5b37b5b9a17a304587dae66aea930d3")
        assertEquals(blank.pixelCountByQuadrant, blank.nonNeutralByQuadrant)
        assertEquals(129.26413054627724, blank.rgbVariance, 0.000001)
        val detailed = samples.getValue("8470f36ec7a6b88797fb2a63a45f7c91921ca8c220cb019f180818b144f210b9")
        assertEquals(249.13815178104778, detailed.rgbVariance, 0.000001)
        assertTrue(blank.rgbVariance < NativeOpeningRasterPixels.MIN_RGB_VARIANCE)
        assertTrue(detailed.rgbVariance > NativeOpeningRasterPixels.MIN_RGB_VARIANCE)
    }

    @Test fun replayOfOriginalTimestampsFindsDetailedRasterAtNineHundredMsWithoutRewritingTheNativeFailure() {
        val cases = fixtures().filter { it.session == "d20-s21-source11" }
        val samples = cases.map { it.sha }.distinct().associateWith(::inspectOriginal)
        val window = NativeRasterOpeningWindow()
        cases.forEach { window.observe(it.requestMs, it.callbackMs, samples.getValue(it.sha)) }
        assertEquals(896L, window.firstVisibleRequestMs)
        assertEquals(900L, window.firstVisibleCallbackMs)
        assertEquals(38, window.visibleSamples)
        assertTrue(window.complete(10_000))
        assertTrue(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }

    @Test fun exactCoverageNeedsSixtyPercentOfEveryQuarterAndCountsEveryRoiPixel() {
        fun covered(columns: Int) = NativeOpeningRasterPixels.inspect(200, 200) { x, y ->
            val localX = if (x < 100) x - 20 else x - 100
            if (localX < columns) {
                if (y % 2 == 0) 0xff80a050.toInt() else 0xffc0d090.toInt()
            } else NativeOpeningRasterPixels.RENDERER_BACKGROUND
        }
        val enough = covered(48)
        assertEquals(listOf(6400, 6400, 5600, 5600), enough.pixelCountByQuadrant)
        assertEquals(listOf(3840, 3840, 3360, 3360), enough.nonNeutralByQuadrant)
        assertTrue(enough.visible)
        assertFalse(covered(47).visible)
        val nativeGeometry = textured()
        assertEquals(listOf(8576, 8576, 7488, 7488), nativeGeometry.pixelCountByQuadrant)
        assertEquals(32_128, nativeGeometry.pixelCountByQuadrant.sum())
    }

    @Test fun neutralToleranceIsInclusiveThreePerChannelAndDoesNotInventTexture() {
        val tolerated = solid(0xfff3ebe8.toInt()) // (+3,-3,+3) against #F0EEE5.
        assertEquals(tolerated.pixelCountByQuadrant, tolerated.neutralByQuadrant)
        assertFalse(tolerated.visible)
        val beyond = solid(0xfff4eee5.toInt())
        assertEquals(beyond.pixelCountByQuadrant, beyond.nonNeutralByQuadrant)
        assertFalse(beyond.visible)
    }

    @Test fun uniformSource8BeigeAndOtherSolidColoursAreNoLongerRasterWitnesses() {
        listOf(0xfff2efe9.toInt(), 0xffe0e0e0.toInt(), 0xffff0000.toInt()).forEach {
            val sample = solid(it)
            assertEquals(0.0, sample.rgbVariance, 0.0)
            assertFalse(sample.visible)
        }
    }

    @Test fun neutralRendererAndSparseMarkerCannotCertifyRaster() {
        val sample = NativeOpeningRasterPixels.inspect(160, 335) { x, y ->
            if ((x - 80) * (x - 80) + (y - 167) * (y - 167) < 5 * 5) 0xff218679.toInt()
            else NativeOpeningRasterPixels.RENDERER_BACKGROUND
        }
        assertFalse(sample.visible)
        assertTrue(sample.nonNeutralByQuadrant.sum() < 100)
    }

    @Test fun missingQuarterAndTransparentPixelsRemainUnavailable() {
        assertFalse(NativeOpeningRasterPixels.inspect(160, 335) { x, y ->
            if (x < 80 && y < 167) NativeOpeningRasterPixels.RENDERER_BACKGROUND
            else if ((x + y) % 2 == 0) 0xffd6dda3.toInt() else 0xff9ebf89.toInt()
        }.visible)
        assertFalse(NativeOpeningRasterPixels.inspect(160, 335) { x, y ->
            if (x == 16 && y == 33) 0x00d6dda3 else if ((x + y) % 2 == 0) 0xffd6dda3.toInt() else 0xff9ebf89.toInt()
        }.visible)
        assertFalse(solid(0x00f2efe9).visible)
    }

    @Test fun source8ShortNeutralReopenCannotBeAdmittedAsACompleteWindow() {
        val cases = fixtures().filter { it.phase == "reopen-baseline" }
        val window = NativeRasterOpeningWindow()
        cases.forEach { window.observe(it.requestMs, it.callbackMs, inspectOriginal(it.sha)) }
        assertFalse(window.complete(525))
        assertFalse(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }

    @Test fun actualObservedWindowAndPixelCallbackBoundControlTheTwoStrictDeadlines() {
        val raster = textured()
        val fast = NativeRasterOpeningWindow()
        fast.observe(20, 40, solid(NativeOpeningRasterPixels.RENDERER_BACKGROUND))
        fast.observe(250, 299, raster)
        fast.observe(9750, 9760, raster)
        assertFalse(fast.complete(9999)); assertTrue(fast.complete(10000))
        assertTrue(fast.visibleBeforeOneSecond()); assertTrue(fast.seenZoneBeforeThreeHundredMs())
        val slow = NativeRasterOpeningWindow()
        slow.observe(280, 300, raster)
        assertTrue(slow.visibleBeforeOneSecond()); assertFalse(slow.seenZoneBeforeThreeHundredMs())
        val late = NativeRasterOpeningWindow()
        late.observe(990, 1000, raster)
        assertFalse(late.visibleBeforeOneSecond())
    }

    @Test fun aDetailedRasterOutsideTheCalibratedFixtureCannotSatisfyEitherDeadline() {
        val window = NativeRasterOpeningWindow()
        val raster = textured()
        assertTrue(raster.visible)
        window.observe(100, 150, raster, fixtureMatches = false)
        window.observe(9750, 9800, raster, fixtureMatches = false)
        assertTrue(window.complete(10_000))
        assertEquals(0, window.visibleSamples)
        assertNull(window.firstVisibleCallbackMs)
        assertFalse(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }

    @Test fun aFastFirstFrameAndElapsedTimeAloneCannotCertifyTenSecondsOfObservation() {
        val raster = textured()
        val window = NativeRasterOpeningWindow()
        window.observe(100, 150, raster)
        assertTrue(window.visibleBeforeOneSecond())
        assertFalse(window.complete(10_000))
        window.observe(9750, 9800, raster)
        assertTrue(window.complete(10_000))
        val lateAttachment = NativeRasterOpeningWindow()
        lateAttachment.observe(2000, 2050, raster)
        lateAttachment.observe(9750, 9800, raster)
        assertFalse(lateAttachment.complete(10_000))
    }

    @Test(expected = IllegalArgumentException::class) fun reversedPixelTimestampsAreRejected() {
        NativeRasterOpeningWindow().observe(100, 99, textured())
    }

    @Test(expected = IllegalArgumentException::class) fun undersizedGeometryCannotBecomePixelEvidence() {
        NativeOpeningRasterPixels.inspect(63, 335) { _, _ -> 0xff00ff00.toInt() }
    }
}
