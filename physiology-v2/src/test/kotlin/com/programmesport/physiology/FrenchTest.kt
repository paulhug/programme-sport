package com.programmesport.physiology

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mise en forme française : nombres, durées, accords (mission 2 §2). */
class FrenchTest {

    @Test
    fun accordHandlesSingularAndPlural() {
        assertEquals("1 jour", French.accord(1, "jour"))
        assertEquals("0 jour", French.accord(0, "jour"))
        assertEquals("2 jours", French.accord(2, "jour"))
        assertEquals("13 jours", French.accord(13, "jour"))
        assertEquals("1 séance", French.accord(1, "séance"))
        assertEquals("24 séances", French.accord(24, "séance"))
        assertEquals("1 nuit", French.accord(1, "nuit"))
        assertEquals("28 nuits", French.accord(28, "nuit"))
    }

    @Test
    fun numbersUseFrenchDecimalComma() {
        assertEquals("360", French.number(360.0))
        assertEquals("386,65", French.number(386.651611, 2))
        assertEquals("inconnu", French.number(Double.NaN))
    }

    @Test
    fun durationsRoundToMinutes() {
        assertEquals("5 h 40", French.hoursMinutes(5L * 3600 + 40 * 60))
        assertEquals("7 h 05", French.hoursMinutes(7L * 3600 + 5 * 60))
        assertEquals("45 min", French.hoursMinutes(45 * 60))
        assertEquals("2 min", French.hoursMinutes(90)) // 1,5 min arrondie à 2
    }
}
