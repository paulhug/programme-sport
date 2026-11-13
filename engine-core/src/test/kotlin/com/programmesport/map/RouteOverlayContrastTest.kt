package com.programmesport.map

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.*
import org.junit.Test

/** WCAG sRGB calculation, independent of contour rendering. Eight pairs, matched to the basemap mode. */
class RouteOverlayContrastTest {
    private fun luminance(hex: String): Double {
        val values = listOf(1, 3, 5).map { hex.substring(it, it + 2).toInt(16) / 255.0 }
            .map { if (it <= .04045) it / 12.92 else ((it + .055) / 1.055).pow(2.4) }
        return .2126 * values[0] + .7152 * values[1] + .0722 * values[2]
    }
    private fun ratio(a: String, b: String): Double {
        val x = luminance(a); val y = luminance(b)
        return (max(x, y) + .05) / (min(x, y) + .05)
    }
    @Test fun eightModePairedLineColoursExceedThreeWithoutCountingTheContour() {
        val expected = listOf(5.691615930139047, 4.001821699572101,
            5.980314265247997, 4.204807859609978,
            7.002638974465194, 5.129130341277333,
            5.6930772143495245, 4.169932961249781)
        var index = 0
        for (dark in listOf(false, true)) {
            val ground = VectorBasemapStyle.palette(dark)
            assertEquals(if (dark) "#25332A" else "#CDDCC8", ground.vegetation)
            assertEquals(if (dark) "#28485A" else "#8DBDCF", ground.water)
            val line = RouteOverlayStyle.palette(dark)
            for ((role, colour) in listOf("route" to line.route, "measured" to line.measured)) {
                for ((background, hex) in listOf("forest" to ground.vegetation, "water" to ground.water)) {
                    val value = ratio(colour, hex)
                    assertEquals(expected[index++], value, 1e-12)
                    assertTrue("$role/$dark/$background = $value", value >= 3.0)
                    println("D48 mode=${if(dark) "dark" else "light"} role=$role colour=$colour background=$background/$hex contrast=$value contour_counted=false")
                }
            }
        }
        assertEquals(8, index)
    }
    @Test fun contourAddsOnePointFivePixelsOnEachSideWithoutChangingLineWidth() {
        assertEquals("#FFFFFF", RouteOverlayStyle.palette(false).contour)
        assertEquals("#111312", RouteOverlayStyle.palette(true).contour)
        for (lineWidth in listOf(4f, 4.5f))
            assertEquals(1.5f, (RouteOverlayStyle.haloWidth(lineWidth) - lineWidth) / 2, 0f)
    }
    @Test fun aSingleHexCannotMeetThreeAgainstBothLightAndDarkWater() {
        val lightWater = VectorBasemapStyle.palette(false).water
        val darkWater = VectorBasemapStyle.palette(true).water
        // Even white on light water and black on dark water are below three.
        assertTrue(ratio("#FFFFFF", lightWater) < 3)
        assertTrue(ratio("#000000", darkWater) < 3)
        val maximumAgainstLightWater = (luminance(lightWater) + .05) / 3 - .05
        val minimumAgainstDarkWater = 3 * (luminance(darkWater) + .05) - .05
        assertTrue(minimumAgainstDarkWater > maximumAgainstLightWater)
    }
}
