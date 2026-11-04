package com.programmesport.adaptive

import kotlin.math.abs

/** A closed pixel witness for the unchanged OSM opening viewport (45,6).
 * CW-UX27-069: calibrated against all 46 source11 opening PNGs and four source8
 * neutral reopen PNGs. This deliberately replaces the source8 beige-only witness.
 * Not a classifier for arbitrary terrain, pan/zoom frames, screenshots or SDK callbacks.
 */
object NativeOpeningRasterPixels {
    const val FIXTURE = "osm-public-45-6-background-coverage-rgb-variance-v2"
    // NativeRouteMap fits the fixture's single public origin at zoom 15 once
    // the view has dimensions. Its initial remembered zoom 14 is transient.
    // This only describes the tested view; it never moves the real camera.
    const val OPENING_ZOOM = 15.0

    fun matchesOpeningViewport(latitude: Double?, longitude: Double?, zoom: Double,
        bearing: Double, tilt: Double, isOsm: Boolean): Boolean =
        latitude != null && longitude != null && abs(latitude - 45.0) < 0.00001 &&
            abs(longitude - 6.0) < 0.00001 && abs(zoom - OPENING_ZOOM) < 0.01 &&
            minOf(abs(bearing), abs(bearing - 360.0)) < 0.01 && abs(tilt) < 0.01 && isOsm

    const val WINDOW_MS = 10_000L
    const val VISIBLE_DEADLINE_MS = 1_000L
    const val SEEN_ZONE_DEADLINE_MS = 300L
    const val RENDERER_BACKGROUND = 0xfff0eee5.toInt()
    const val BACKGROUND_TOLERANCE = 3
    const val MIN_NON_NEUTRAL_PERCENT = 60
    const val ROI_LEFT_PERCENT = 10
    const val ROI_RIGHT_PERCENT = 90
    const val ROI_TOP_PERCENT = 10
    const val ROI_BOTTOM_PERCENT = 85
    // Mean of the three population channel variances, in squared RGB8 units.
    // The first source11 blank view plus its text has 129.264; detailed source11
    // rasters have 249.138..609.984. The four source8 neutral reopens have 29.478.
    // Coverage alone would wrongly accept that first, differently coloured blank view.
    const val MIN_RGB_VARIANCE = 192.0

    data class Sample(
        val nonNeutralByQuadrant: List<Int>,
        val neutralByQuadrant: List<Int>,
        val pixelCountByQuadrant: List<Int>,
        val opaqueByQuadrant: List<Int>,
        val rgbVariance: Double,
    ) {
        val visible: Boolean get() = rgbVariance >= MIN_RGB_VARIANCE && (0..3).all { q ->
            pixelCountByQuadrant[q] > 0 && opaqueByQuadrant[q] == pixelCountByQuadrant[q] &&
                nonNeutralByQuadrant[q].toLong() * 100 >=
                pixelCountByQuadrant[q].toLong() * MIN_NON_NEUTRAL_PERCENT
        }
    }

    fun inspect(width: Int, height: Int, argb: (Int, Int) -> Int): Sample {
        require(width >= 64 && height >= 64) { "CW069_PIXEL_GEOMETRY_TOO_SMALL" }
        val nonNeutral = IntArray(4)
        val neutral = IntArray(4)
        val count = IntArray(4)
        val opaque = IntArray(4)
        val sums = LongArray(3)
        val squares = LongArray(3)
        // Count EVERY pixel in the unchanged interior ROI, not a sparse grid.
        // Window quarters split at the actual centre; the footer/outer edges remain
        // outside the witness. The 160 x 335 native capture has 32,128 ROI pixels.
        for (y in height * ROI_TOP_PERCENT / 100 until height * ROI_BOTTOM_PERCENT / 100) {
            for (x in width * ROI_LEFT_PERCENT / 100 until width * ROI_RIGHT_PERCENT / 100) {
                val pixel = argb(x, y)
                val q = (if (y >= height / 2) 2 else 0) + if (x >= width / 2) 1 else 0
                count[q]++
                val red = pixel ushr 16 and 255
                val green = pixel ushr 8 and 255
                val blue = pixel and 255
                sums[0] += red; sums[1] += green; sums[2] += blue
                squares[0] += red.toLong() * red
                squares[1] += green.toLong() * green
                squares[2] += blue.toLong() * blue
                if (pixel ushr 24 >= 250) {
                    opaque[q]++
                    if (abs(red - 240) <= BACKGROUND_TOLERANCE &&
                        abs(green - 238) <= BACKGROUND_TOLERANCE &&
                        abs(blue - 229) <= BACKGROUND_TOLERANCE
                    ) neutral[q]++ else nonNeutral[q]++
                }
            }
        }
        val total = count.sum().toDouble()
        val variance = (0..2).sumOf { c ->
            val mean = sums[c] / total
            (squares[c] / total - mean * mean).coerceAtLeast(0.0)
        } / 3.0
        return Sample(nonNeutral.toList(), neutral.toList(), count.toList(), opaque.toList(), variance)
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

    fun observe(requestMs: Long, callbackMs: Long, pixels: NativeOpeningRasterPixels.Sample, fixtureMatches: Boolean = true) =
        record(requestMs, callbackMs, pixels.visible, fixtureMatches)

    fun observeVector(requestMs: Long, callbackMs: Long, pixels: NativeOpeningVectorPixels.Sample, fixtureMatches: Boolean) =
        record(requestMs, callbackMs, pixels.visible, fixtureMatches)

    private fun record(requestMs: Long, callbackMs: Long, pixelsVisible: Boolean, fixtureMatches: Boolean) {
        require(requestMs >= 0 && requestMs >= lastRequest && callbackMs >= requestMs && callbackMs >= lastCallback) {
            "CW068_PIXEL_TIMESTAMPS_NOT_MONOTONIC"
        }
        if (samples == 0) firstRequestMs = requestMs
        lastRequest = requestMs; lastCallback = callbackMs; samples++
        if (pixelsVisible && fixtureMatches) {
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
