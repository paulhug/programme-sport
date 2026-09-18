package com.programmesport

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PreferredHealthAggregateTest {
    private val start = Instant.parse("2026-09-16T00:00:00Z")

    private fun h(hour: Long) = start.plusSeconds(hour * 3600)

    @Test
    fun overlapsAreMergedAndOtherSourcesOnlyFillExactGaps() = runBlocking {
        val calls = mutableListOf<Triple<Instant, Instant, Boolean>>()
        val result =
            preferredHealthAggregate(
                start,
                h(24),
                listOf(
                    HealthCoverage(h(4), h(12)),
                    HealthCoverage(h(10), h(16)),
                    HealthCoverage(h(16), h(20)),
                ),
            ) { a, b, samsung ->
                calls += Triple(a, b, samsung)
                if (samsung && a == h(4))
                    HealthAggregate(8000.0, listOf(HealthSourcePriority.SAMSUNG))
                else if (samsung) HealthAggregate(null, emptyList())
                else HealthAggregate(1000.0, listOf("com.other"))
            }
        assertEquals(
            listOf(
                Triple(start, h(4), true),
                Triple(start, h(4), false),
                Triple(h(4), h(20), true),
                Triple(h(20), h(24), true),
                Triple(h(20), h(24), false),
            ),
            calls,
        )
        assertEquals(10000.0, result.value!!, 0.0)
        assertEquals(setOf(HealthSourcePriority.SAMSUNG, "com.other"), result.origins.toSet())
    }

    @Test
    fun recordedZeroFromSamsungDoesNotFallBackToACompetingTotal() = runBlocking {
        val result =
            preferredHealthAggregate(start, h(24), listOf(HealthCoverage(h(-2), h(30)))) {
                a,
                b,
                samsung ->
                assertTrue(samsung)
                assertEquals(start, a)
                assertEquals(h(24), b)
                HealthAggregate(0.0, listOf(HealthSourcePriority.SAMSUNG))
            }
        assertEquals(0.0, result.value!!, 0.0)
    }

    @Test
    fun absenceOfSamsungKeepsOtherOriginsAndNoDataRemainsUnknown() = runBlocking {
        for (value in listOf(null, 6000.0)) {
            val expected = HealthAggregate(value, listOf("com.balance"))
            val result =
                preferredHealthAggregate(start, h(24), emptyList()) { _, _, samsung ->
                    if (samsung) HealthAggregate(null, emptyList()) else expected
                }
            assertEquals(expected, result)
        }
    }

    @Test
    fun disappearingSamsungOrOneFailedGapRejectsTheEntireTotal() = runBlocking {
        var failed = false
        try {
            preferredHealthAggregate(start, h(24), listOf(HealthCoverage(h(8), h(16)))) {
                _,
                _,
                samsung ->
                HealthAggregate(if (samsung) null else 1000.0, emptyList())
            }
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
        failed = false
        try {
            preferredHealthAggregate(start, h(24), listOf(HealthCoverage(start, h(16)))) {
                a,
                _,
                samsung ->
                if (!samsung) throw SecurityException("revoked")
                if (a == start) HealthAggregate(5000.0, listOf(HealthSourcePriority.SAMSUNG))
                else HealthAggregate(null, emptyList())
            }
        } catch (_: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun elapsedDayCanBe23Or25HoursWithoutDuplicatingMidnightAndUnknownGapsAddNoSource() =
        runBlocking {
            for (hours in listOf(23L, 25L)) {
                val result =
                    preferredHealthAggregate(
                        start,
                        h(hours),
                        listOf(HealthCoverage(h(-1), h(8))),
                    ) { a, b, samsung ->
                        if (samsung && a == start) {
                            assertEquals(start, a)
                            HealthAggregate(8.0, listOf(HealthSourcePriority.SAMSUNG))
                        } else if (samsung) HealthAggregate(null, emptyList())
                        else {
                            assertEquals(h(8), a)
                            assertEquals(h(hours), b)
                            HealthAggregate(null, listOf("ignored"))
                        }
                    }
                assertEquals(8.0, result.value!!, 0.0)
                assertEquals(listOf(HealthSourcePriority.SAMSUNG), result.origins)
            }
        }

    @Test
    fun excessiveFragmentationAndInvalidValuesCannotProduceATotal() = runBlocking {
        var calls = 0
        var failed = false
        val fragments =
            (0..120).map {
                HealthCoverage(start.plusSeconds(it * 3L), start.plusSeconds(it * 3L + 1))
            }
        try {
            preferredHealthAggregate(start, h(24), fragments) { _, _, _ ->
                calls++
                HealthAggregate(1.0, listOf(HealthSourcePriority.SAMSUNG))
            }
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(0, calls)
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0)) {
            failed = false
            try {
                preferredHealthAggregate(start, h(24), listOf(HealthCoverage(start, h(24)))) {
                    _,
                    _,
                    _ ->
                    HealthAggregate(bad, listOf(HealthSourcePriority.SAMSUNG))
                }
            } catch (_: IllegalArgumentException) {
                failed = true
            }
            assertTrue(failed)
        }
    }

    @Test
    fun aRecordStartingBeforeLookbackCannotBeMistakenForAMissingSamsungRangeEvenAtZero() =
        runBlocking {
            for (value in listOf(0.0, 8.0)) {
                var fallbackCalled = false
                var failed = false
                try {
                    preferredHealthAggregate(start, h(24), emptyList()) { _, _, samsung ->
                        if (!samsung) fallbackCalled = true
                        HealthAggregate(value, listOf(HealthSourcePriority.SAMSUNG))
                    }
                } catch (_: IllegalArgumentException) {
                    failed = true
                }
                assertTrue(failed)
                assertFalse(fallbackCalled)
            }
        }
}
