package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class PaceFormatTest {
    @Test fun `342 seconds per km is 5:42/km`() {
        assertEquals("5:42/km", PaceFormat.perKm(342.0))
    }

    @Test fun `one minute per km is 1:00/km`() {
        assertEquals("1:00/km", PaceFormat.perKm(60.0))
    }

    @Test fun `negative or non finite pace is a dash`() {
        assertEquals("—", PaceFormat.perKm(-1.0))
        assertEquals("—", PaceFormat.perKm(Double.NaN))
        assertEquals("—", PaceFormat.perKm(Double.POSITIVE_INFINITY))
    }

    @Test fun `speed uses a french comma with one decimal`() {
        assertEquals("18,5 km/h", PaceFormat.speedKmh(18.54))
        assertEquals("10,0 km/h", PaceFormat.speedKmh(10.0))
    }

    @Test fun `negative or non finite speed is a dash`() {
        assertEquals("—", PaceFormat.speedKmh(-5.0))
        assertEquals("—", PaceFormat.speedKmh(Double.NaN))
    }

    @Test fun `one hour five minutes is 1 h 05`() {
        assertEquals("1 h 05", PaceFormat.duration(3900))
    }

    @Test fun `forty five minutes is 45 min`() {
        assertEquals("45 min", PaceFormat.duration(2700))
        assertEquals("0 min", PaceFormat.duration(0))
    }

    @Test fun `beyond 24 hours shows days and negative is a dash`() {
        assertEquals("2 j 3 h", PaceFormat.duration(2 * 86400 + 3 * 3600))
        assertEquals("—", PaceFormat.duration(-1))
    }
}
