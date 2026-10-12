package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ChartSamplingTest {
    @Test fun largeSeriesKeepsExtremaGapsEndpointsAndOrderWithinBudget() {
        val values = MutableList<Double?>(100_000) { 50.0 }
        values[21987] = 901.0; values[70122] = -302.0; values[481] = null
        val kept = ChartSampling.indices(values)
        assertTrue(kept.size <= 320)
        assertTrue(kept.containsAll(listOf(0, 99999, 21987, 70122, 481)))
        assertEquals(kept.distinct().sorted(), kept)
        assertEquals(100_000, values.size)
    }
    @Test fun smallEmptyAndConstantSeriesStayExact() {
        assertTrue(ChartSampling.indices(emptyList()).isEmpty())
        assertEquals(listOf(0, 1, 2), ChartSampling.indices(listOf(null, 3.0, 3.0)))
        assertEquals(listOf(0), ChartSampling.indices(listOf(0.0)))
    }
}
