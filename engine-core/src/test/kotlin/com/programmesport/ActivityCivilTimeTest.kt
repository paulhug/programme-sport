package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityCivilTimeTest {
    @Test fun capturedAndUnknownZonesDatesTravelAndDst() { assertEquals(18,ActivityCivilTimeChecks.run()) }
}
