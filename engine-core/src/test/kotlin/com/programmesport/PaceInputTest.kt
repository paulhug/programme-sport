package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PaceInputTest {
    @Test
    fun decimalMinutesConvertToTheSamePhysicalPaceAsClockNotation() {
        assertEquals(300, PaceInput.parseMinutes("5"))
        assertEquals(330, PaceInput.parseMinutes("5,5"))
        assertEquals(330, PaceInput.parseMinutes("5.5"))
        assertEquals(375, PaceInput.parseMinutes(" 6,25 "))
        assertEquals(330, PaceInput.parseMinutes("5:30"))
        assertEquals(318, PaceInput.parseMinutes("5,30"))
        assertEquals("5 min 18 s pour parcourir 1 km", PaceInput.explanation(318))
        val pace = PaceInput.parseMinutes("5,5")
        assertEquals(
            10000.0,
            RouteMath.target(
                RouteRequest(GeoPoint(48.0, 2.0), durationSeconds = 3300, paceSecondsPerKm = pace)
            ),
            .001,
        )
    }

    @Test
    fun invalidAndOutOfRangeInputIsNeverSilentlyCoerced() {
        assertNull(PaceInput.parseMinutes(" "))
        for (s in
            listOf(
                "-5",
                "0",
                "1,9",
                "30,01",
                "5:60",
                "5:99",
                "NaN",
                "Infinity",
                "5e2",
                "5,5,5",
                "5 30",
                "1:02:03",
                "999999999999999999999999999999999999",
            )) {
            assertThrows(s, IllegalArgumentException::class.java) { PaceInput.parseMinutes(s) }
        }
        assertEquals(3600, PaceInput.parseMinutes("60", TravelMode.WALK))
        assertThrows(IllegalArgumentException::class.java) {
            PaceInput.parseMinutes("60", TravelMode.RUN)
        }
    }

    @Test
    fun displayingAndSavingAnExistingPacePreservesEveryStoredSecond() {
        for (seconds in 120..1800) assertEquals(
            seconds,
            PaceInput.parseMinutes(PaceInput.minutesText(seconds)),
        )
        for (seconds in 240..3600) assertEquals(
            seconds,
            PaceInput.parseMinutes(PaceInput.minutesText(seconds), TravelMode.WALK),
        )
    }
}
