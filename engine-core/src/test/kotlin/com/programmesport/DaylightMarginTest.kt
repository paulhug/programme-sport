package com.programmesport

import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class DaylightMarginTest {
    @Test fun `two hours of daylight left is a comfortable margin`() {
        assertEquals(120L, DaylightMargin.minutes(LocalTime.of(18, 0), LocalTime.of(20, 0)))
        assertEquals("Marge confortable (2 h 00)", DaylightMargin.labelFr(120))
    }

    @Test fun `thirty minutes left is a short margin`() {
        assertEquals(30L, DaylightMargin.minutes(LocalTime.of(19, 30), LocalTime.of(20, 0)))
        assertEquals("Marge courte avant la nuit (30 min)", DaylightMargin.labelFr(30))
    }

    @Test fun `arrival after sunset needs a headlamp`() {
        assertEquals(-60L, DaylightMargin.minutes(LocalTime.of(21, 0), LocalTime.of(20, 0)))
        assertEquals("Arrivée après la nuit : prévoir une frontale", DaylightMargin.labelFr(-60))
    }

    @Test fun `fifty nine minutes is still a short margin`() {
        assertEquals("Marge courte avant la nuit (59 min)", DaylightMargin.labelFr(59))
    }

    @Test fun `exactly sixty minutes switches to the comfortable label`() {
        assertEquals("Marge confortable (1 h 00)", DaylightMargin.labelFr(60))
        assertEquals(0L, DaylightMargin.minutes(LocalTime.of(20, 0), LocalTime.of(20, 0)))
        assertEquals("Marge courte avant la nuit (0 min)", DaylightMargin.labelFr(0))
    }
}
