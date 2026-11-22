package com.programmesport

import com.programmesport.healtharchive.HealthDailyOriginSelection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PreferredWholeDayHealthAggregateTest {
    private val samsung = HealthDailyOriginSelection.SAMSUNG
    private val wear = HealthDailyOriginSelection.SAMSUNG_WEAR
    private val garmin = HealthDailyOriginSelection.GARMIN
    private val phone = "synthetic.phone"

    @Test fun preferredSamsungIsQueriedEvenWhenTheSystemDiscoveryOnlyReportsThePhone() = runBlocking {
        val calls = mutableListOf<String?>()
        val selected = preferredWholeDayHealthAggregate { source ->
            calls += source
            when (source) {
                null -> HealthAggregate(11000.0, listOf(phone))
                samsung -> HealthAggregate(7000.0, listOf(samsung))
                else -> error("The selected whole day needs no competing source")
            }
        }
        assertEquals(7000.0, selected.value!!, 0.0)
        assertEquals(listOf(samsung), selected.origins)
        assertEquals(listOf(null, samsung), calls)
    }

    @Test fun wearThenGarminTakePriorityWithoutAddingACompetingCounter() = runBlocking {
        for (hasWear in listOf(true, false)) {
            val selected = preferredWholeDayHealthAggregate { source -> when (source) {
                null -> HealthAggregate(19000.0, listOf(phone, garmin, wear))
                samsung -> HealthAggregate(null, emptyList())
                wear -> HealthAggregate(if (hasWear) 4000.0 else null, if (hasWear) listOf(wear) else emptyList())
                garmin -> HealthAggregate(6000.0, listOf(garmin))
                phone -> HealthAggregate(9000.0, listOf(phone))
                else -> error("Unknown synthetic source")
            } }
            assertEquals(if (hasWear) 4000.0 else 6000.0, selected.value!!, 0.0)
            assertEquals(listOf(if (hasWear) wear else garmin), selected.origins)
        }
    }

    @Test fun recordedZeroIsARealValueButUnattributedOrMissingDataNeverCreatesAZero() = runBlocking {
        val zero = preferredWholeDayHealthAggregate { source ->
            if (source == null) HealthAggregate(9000.0, listOf(samsung, phone))
            else if (source == samsung) HealthAggregate(0.0, listOf(samsung))
            else error("A recorded zero must not be replaced")
        }
        assertEquals(0.0, zero.value!!, 0.0)
        val absent = preferredWholeDayHealthAggregate { source ->
            if (source == null) HealthAggregate(0.0, emptyList()) else HealthAggregate(null, emptyList())
        }
        assertNull(absent.value)
        assertTrue(absent.origins.isEmpty())
    }

    @Test fun aSourceThatChangesDuringAFilteredReadRejectsTheWholeResult() = runBlocking {
        try {
            preferredWholeDayHealthAggregate { source ->
                if (source == null) HealthAggregate(9000.0, listOf(samsung))
                else HealthAggregate(9000.0, listOf(garmin))
            }
            fail("Cross-source data cannot be labelled as the requested origin")
        } catch (_: IllegalArgumentException) { }
    }
}
