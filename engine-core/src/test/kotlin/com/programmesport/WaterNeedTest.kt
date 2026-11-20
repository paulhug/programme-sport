package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class WaterNeedTest {
    @Test fun `two hours at moderate temperature need one litre`() {
        assertEquals(1.0, WaterNeed.liters(2.0, null, 0.0), 1e-9)
    }

    @Test fun `hot weather above 25 degrees adds a quarter litre per hour`() {
        assertEquals(1.5, WaterNeed.liters(2.0, 30.0, 0.0), 1e-9)
    }

    @Test fun `very hot weather and ascent round up to the next quarter litre`() {
        assertEquals(1.5, WaterNeed.liters(1.0, 35.0, 600.0), 1e-9)
    }

    @Test fun `ascent adds a tenth of litre per 300 metres`() {
        assertEquals(1.75, WaterNeed.liters(3.0, 20.0, 100.0), 1e-9)
    }

    @Test fun `zero effort with ascent only counts the ascent term`() {
        assertEquals(0.25, WaterNeed.liters(0.0, null, 600.0), 1e-9)
    }

    @Test fun `negative effort is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { WaterNeed.liters(-1.0, null, 0.0) }
    }
}
