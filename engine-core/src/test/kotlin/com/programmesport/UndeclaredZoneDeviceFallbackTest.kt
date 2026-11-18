package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.TimeZone

/**
 * Audit bêta, suite de C : sans fuseau déclaré, le moteur (modèle de soi, planificateur, simulateur)
 * suit le fuseau de l'appareil, comme Settings.civilZone. Un fuseau déclaré illisible reste UTC signalé.
 */
class UndeclaredZoneDeviceFallbackTest {
    private fun <T> inLosAngeles(block: () -> T): T {
        val previous = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        try { return block() } finally { TimeZone.setDefault(previous) }
    }

    @Test fun selfModelFollowsTheDeviceWhenNothingIsDeclared() = inLosAngeles {
        val zone = declaredZone(Settings())
        assertEquals(ZoneId.of("America/Los_Angeles"), zone.id)
        assertFalse(zone.fellBackToUtc)
    }

    @Test fun anUnreadableDeclaredZoneStillFallsBackToSignalledUtc() = inLosAngeles {
        val zone = declaredZone(Settings(timeZoneId = "Not/AZone"))
        assertEquals("Z", zone.id.id)
        assertTrue(zone.fellBackToUtc)
    }

    @Test fun plannerAndSimulatorFollowTheDeviceWhenNothingIsDeclared() = inLosAngeles {
        assertEquals("America/Los_Angeles", SportPlanner.zoneOf(Settings()).id)
        assertEquals("UTC", SportPlanner.zoneOf(Settings(timeZoneId = "Not/AZone")).id)
    }
}
