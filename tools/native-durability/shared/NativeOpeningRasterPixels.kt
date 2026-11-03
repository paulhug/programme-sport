package com.programmesport.adaptive

import kotlin.math.abs

/** A closed pixel witness for the unchanged OSM opening viewport (45,6).
 * Calibrated against the source8 original PNGs reviewed in CW-UX27-068.
 * Not a classifier for arbitrary terrain, pan/zoom frames, screenshots or SDK callbacks.
 */
object NativeOpeningRasterPixels {
    const val FIXTURE = "osm-public-45-6-f0eee5-f2efe9-v1"
    const val GRID = 32
    const val SAMPLES = GRID * GRID
    const val WINDOW_MS = 10_000L
    const val VISIBLE_DEADLINE_MS = 1_000L
    const val SEEN_ZONE_DEADLINE_MS = 300L
    const val RENDERER_BACKGROUND = 0xfff0eee5.toInt()
    const val CALIBRATED_RASTER = 0xfff2efe9.toInt()

    data class Sample(val rasterByQuadrant: List<Int>, val neutralByQuadrant: List<Int>) {
        val visible: Boolean get() = rasterByQuadrant.all { it * 100 >= (SAMPLES / 4) * 80 }
    }

    fun inspect(width: Int, height: Int, argb: (Int, Int) -> Int): Sample {
        require(width >= 64 && height >= 64) { "CW068_PIXEL_GEOMETRY_TOO_SMALL" }
        val raster = IntArray(4)
        val neutral = IntArray(4)
        for (gy in 0 until GRID) for (gx in 0 until GRID) {
            // Interior ROI, excluding all edges and the attribution/footer. The sparse
            // central marker cannot satisfy >=80% of each independent quadrant.
            val x = (width * (0.10 + 0.80 * (gx + 0.5) / GRID)).toInt()
            val y = (height * (0.10 + 0.75 * (gy + 0.5) / GRID)).toInt()
            val pixel = argb(x, y)
            val q = (gy / (GRID / 2)) * 2 + gx / (GRID / 2)
            if (matches(pixel, CALIBRATED_RASTER)) raster[q]++
            if (matches(pixel, RENDERER_BACKGROUND)) neutral[q]++
        }
        return Sample(raster.toList(), neutral.toList())
    }

    private fun matches(pixel: Int, expected: Int): Boolean =
        (pixel ushr 24) >= 250 && listOf(16, 8, 0).all { shift ->
            abs(((pixel ushr shift) and 255) - ((expected ushr shift) and 255)) <= 1
        }
}

/** Real PixelCopy request/callback times relative to opening; never accepts a SDK status. */
class NativeRasterOpeningWindow {
    private var lastRequest = -1L
    private var lastCallback = -1L
    var samples = 0; private set
    var firstRequestMs: Long? = null; private set
    var visibleSamples = 0; private set
    var firstVisibleRequestMs: Long? = null; private set
    var firstVisibleCallbackMs: Long? = null; private set
    var lastUnconfirmedRequestMs: Long? = null; private set

    fun observe(requestMs: Long, callbackMs: Long, pixels: NativeOpeningRasterPixels.Sample) {
        require(requestMs >= 0 && requestMs >= lastRequest && callbackMs >= requestMs && callbackMs >= lastCallback) {
            "CW068_PIXEL_TIMESTAMPS_NOT_MONOTONIC"
        }
        if (samples == 0) firstRequestMs = requestMs
        lastRequest = requestMs; lastCallback = callbackMs; samples++
        if (pixels.visible) {
            visibleSamples++
            if (firstVisibleCallbackMs == null) {
                firstVisibleRequestMs = requestMs
                firstVisibleCallbackMs = callbackMs
            }
        } else if (firstVisibleCallbackMs == null) lastUnconfirmedRequestMs = requestMs
    }

    fun complete(observedMs: Long): Boolean = observedMs >= NativeOpeningRasterPixels.WINDOW_MS &&
        observedMs >= lastCallback && samples > 1 && firstRequestMs?.let { it < NativeOpeningRasterPixels.VISIBLE_DEADLINE_MS } == true &&
        lastRequest >= NativeOpeningRasterPixels.WINDOW_MS - 500
    fun visibleBeforeOneSecond(): Boolean = firstVisibleCallbackMs?.let { it < NativeOpeningRasterPixels.VISIBLE_DEADLINE_MS } == true
    fun seenZoneBeforeThreeHundredMs(): Boolean = firstVisibleCallbackMs?.let { it < NativeOpeningRasterPixels.SEEN_ZONE_DEADLINE_MS } == true
}
