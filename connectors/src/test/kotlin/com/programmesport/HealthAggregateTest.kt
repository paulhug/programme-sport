package com.programmesport

import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthAggregateTest {
    @Test
    fun separateMetricRequestsKeepOriginsAndUnknownsSeparate() = runBlocking {
        val start = Instant.parse("2026-09-15T00:00:00Z")
        val end = Instant.parse("2026-09-16T12:00:00Z")
        val calls = mutableListOf<HealthCategory>()
        val output =
            readHealthAggregates(
                setOf(HealthCategory.STEPS, HealthCategory.SLEEP, HealthCategory.WEIGHT),
                HealthWindow(start.toEpochMilli(), end.toEpochMilli(), "UTC"),
            ) { type, from, _ ->
                calls += type
                if (type == HealthCategory.SLEEP)
                    HealthAggregate(if (from == start) 7.5 else null, listOf("sleep.app"))
                else HealthAggregate(if (from == start) 5000.0 else 0.0, listOf("step.app"))
            }
        assertEquals(4, calls.size)
        assertEquals(3, output.size)
        output.forEach {
            val o = Codec.json.decodeFromString<Observation>(it.payload)
            assertTrue(o.source.name.endsWith(if (o.metric == "sleep") "sleep.app" else "step.app"))
        }
        assertEquals(
            1,
            output.count { Codec.json.decodeFromString<Observation>(it.payload).value == 0.0 },
        )
        assertTrue(output.last().payload.contains("journée en cours"))
    }

    @Test
    fun daylightSavingUsesActualDayBoundariesAndDailyIdsRemainStableOnReread() = runBlocking {
        val start = Instant.parse("2026-03-28T23:00:00Z")
        val end = Instant.parse("2026-03-29T22:00:00Z")
        val w = HealthWindow(start.toEpochMilli(), end.toEpochMilli(), "Europe/Paris")
        var elapsed = 0L
        val first =
            readHealthAggregates(setOf(HealthCategory.SLEEP), w) { _, a, b ->
                    elapsed = Duration.between(a, b).toHours()
                    HealthAggregate(8.0, listOf("watch"))
                }
                .single()
        val corrected =
            readHealthAggregates(setOf(HealthCategory.SLEEP), w) { _, _, _ ->
                    HealthAggregate(7.0, listOf("watch"))
                }
                .single()
        assertEquals(23L, elapsed)
        assertEquals(first.entity, corrected.entity)
        assertNotEquals(first.payload, corrected.payload)
    }
}
