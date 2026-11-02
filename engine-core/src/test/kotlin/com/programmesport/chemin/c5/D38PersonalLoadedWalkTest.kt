package com.programmesport.chemin.c5

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D38PersonalLoadedWalkTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val c = ManualProtocolConditions(D38PersonalLoadedWalk.ID, segmentId = "SYNTHETIC A to B via lake", carriedKg = 5.0)
    private fun result() = TestResult("SYNTHETIC-personal", c.protocol, 3600.0, now - 10_000, true, true,
        context = "standardized", version = D38PersonalLoadedWalk.VERSION, conditions = D38PersonalLoadedWalk.benchmarkConditions(c),
        seconds = 3600.0, rpe = 4.0)

    @Test fun exactSameItineraryAndDeclaredMassAreComparableOnlyToPersonalTiming() {
        val a = result()
        val b = a.copy(id = "SYNTHETIC-other", value = 3500.0, seconds = 3500.0, rpe = 7.0)
        assertTrue(D38PersonalLoadedWalk.comparable(pack, a, b, now))
        assertEquals(a, Codec.json.decodeFromString<TestResult>(Codec.json.encodeToString(a)))
        assertEquals(c, ManualBenchmarkProtocols.qualified(pack, a, now))
        assertFalse(D35ManualProtocols.supports(pack.tests.single { it.id == c.protocol }))
        assertNull(D35ManualProtocols.qualified(pack, a))
        assertTrue(D38PersonalLoadedWalk.supports(pack.tests.single { it.id == c.protocol }))
    }

    @Test fun otherUnknownOrForgedConditionsAndVersionsNeverBecomeComparable() {
        val a = result()
        for (other in listOf(c.copy(segmentId = "SYNTHETIC another itinerary"), c.copy(carriedKg = 6.0),
            c.copy(segmentId = null), c.copy(carriedKg = null), c.copy(carriedKg = 0.0), c.copy(carriedKg = Double.NaN),
            c.copy(side = "left"))) {
            val b = a.copy(id = "SYNTHETIC-other", conditions = a.conditions!!.copy(manual = other))
            assertFalse(D38PersonalLoadedWalk.comparable(pack, a, b, now))
        }
        for (b in listOf(a.copy(version = "unknown"), a.copy(seconds = null), a.copy(rpe = null),
            a.copy(rpe = Double.NaN), a.copy(rpe = -1.0), a.copy(rpe = 11.0), a.copy(at = now + 1),
            a.copy(warmupDone = false), a.copy(respected = false), a.copy(value = 0.0, seconds = 0.0),
            a.copy(attempt = "fabricated"), a.copy(conditions = a.conditions!!.copy(warmupDose = 1)))) {
            assertFalse(D38PersonalLoadedWalk.qualified(pack, b, now))
        }
        assertFalse(D38PersonalLoadedWalk.comparable(pack, a, a.copy(rpe = 6.0), now))
        val protocol = pack.tests.single { it.id == c.protocol }
        assertFalse(D38PersonalLoadedWalk.supports(protocol.copy(version = "unknown")))
        assertFalse(D38PersonalLoadedWalk.supports(protocol.copy(metric = "level")))
        assertFalse(D38PersonalLoadedWalk.qualified(pack.copy(tests = pack.tests + protocol), a, now))
    }
}
