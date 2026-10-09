package com.programmesport.experience.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeGapsTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val day = 24 * hour

    @Test
    fun aDailyMetricMissingThreeDaysIsAGapNotASlope() {
        // FC au repos quotidienne : 1, 2, 3, puis rien jusqu'au 7.
        val times = listOf(0L, day, 2 * day, 6 * day, 7 * day)
        val gaps = TimeGaps.of(times)
        assertEquals(1, gaps.size)
        assertEquals(2, gaps.single().afterIndex)
        assertEquals(4 * day, gaps.single().millis)
        assertEquals(listOf(0, 0, 0, 1, 1), TimeGaps.segments(times).toList())
        assertTrue(TimeGaps.summaryFr(gaps)!!.startsWith("1 lacune : aucune mesure pendant"))
    }

    @Test
    fun ordinaryIrregularityIsNotAGap() {
        // Une mesure toutes les 5 min, parfois 10 : cadence normale, jamais coupée.
        val times = (0 until 40).map { it * 5 * min } + listOf(40 * 5 * min + 5 * min)
        assertTrue(TimeGaps.of(times).isEmpty())
        // Un trou de 2 h dans une série à 5 min l'est.
        val withHole = times + listOf(times.last() + 2 * hour, times.last() + 2 * hour + 5 * min)
        assertEquals(1, TimeGaps.of(withHole).size)
        assertNull(TimeGaps.summaryFr(emptyList()))
    }

    @Test
    fun theFloorKeepsShortSkipsTogether() {
        // Série à 1 min : 10 min sans mesure restent sous le plancher de 15 min.
        val times = (0 until 20).map { it * min } + listOf(29 * min, 30 * min)
        assertTrue(TimeGaps.of(times).isEmpty())
    }

    @Test
    fun noInferenceFromTooFewOrUnorderedPoints() {
        assertTrue(TimeGaps.of(listOf(0L, 10 * day)).isEmpty())
        assertTrue(TimeGaps.of(listOf(0L, 2 * day, day, 3 * day)).isEmpty())
        // Instants égaux (deux sources au même instant) : pas de division par zéro, pas de lacune inventée.
        assertTrue(TimeGaps.of(listOf(0L, 0L, 0L, 0L)).isEmpty())
        assertEquals(listOf(0, 0, 0, 0), TimeGaps.segments(listOf(0L, 0L, 0L, 0L)).toList())
    }
}
