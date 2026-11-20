package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RouteDifficultyTest {
    @Test fun `five flat kilometres are easy`() {
        val reading = RouteDifficulty.read(5000.0, 0.0, 0.0)
        assertEquals(DifficultyLevel.EASY, reading.level)
        assertEquals("Facile", reading.level.labelFr)
        assertEquals(5.0, reading.effortKm, 1e-9)
    }

    @Test fun `twelve kilometres with 600 m ascent are medium with effort 18`() {
        val reading = RouteDifficulty.read(12000.0, 600.0, 0.0)
        assertEquals(DifficultyLevel.MEDIUM, reading.level)
        assertEquals(18.0, reading.effortKm, 1e-9)
    }

    @Test fun `twenty kilometres with 1200 up and 1200 down give effort 36 so very hard`() {
        val reading = RouteDifficulty.read(20000.0, 1200.0, 1200.0)
        assertEquals(36.0, reading.effortKm, 1e-9)
        assertEquals(DifficultyLevel.VERY_HARD, reading.level)
    }

    @Test fun `nine flat kilometres take 120 minutes`() {
        assertEquals(120, RouteDifficulty.read(9000.0, 0.0, 0.0).hikingMinutes)
    }

    @Test fun `zero distance is easy with zero minutes`() {
        val reading = RouteDifficulty.read(0.0, 0.0, 0.0)
        assertEquals(DifficultyLevel.EASY, reading.level)
        assertEquals(0, reading.hikingMinutes)
        assertEquals(0.0, reading.effortKm, 1e-9)
    }

    @Test fun `negative distance is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { RouteDifficulty.read(-1.0, 0.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { RouteDifficulty.read(1000.0, -1.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { RouteDifficulty.read(1000.0, 0.0, -1.0) }
    }
}
