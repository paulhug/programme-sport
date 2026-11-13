package com.programmesport.healtharchive

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HealthDailyOriginSelectionTest {
    private val first = LocalDate.of(2026, 10, 24)
    private val samsung = HealthDailyOriginSelection.SAMSUNG
    private val wear = HealthDailyOriginSelection.SAMSUNG_WEAR
    private val garmin = HealthDailyOriginSelection.GARMIN
    private val phone = "synthetic.phone"

    @Test fun samsungAndWearHavePriorityPerDayWithoutAddingTheirTotals() = runBlocking {
        val next = first.plusDays(1)
        val values = mapOf(samsung to mapOf(first to 3000.0), wear to mapOf(first to 3100.0, next to 4200.0),
            garmin to mapOf(first to 5000.0, next to 6000.0), phone to mapOf(first to 7000.0, next to 8000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(2), values.keys, {}) { values[it].orEmpty() }
        assertEquals(PreferredDailyValue(3000.0, samsung), selected[first])
        assertEquals(PreferredDailyValue(4200.0, wear), selected[next])
    }

    @Test fun withoutSamsungGarminReplacesThePhoneInsteadOfAddingAComplement() = runBlocking {
        val values = mapOf(garmin to mapOf(first to 5000.0), phone to mapOf(first to 7000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(1), values.keys, {}) { values[it].orEmpty() }
        assertEquals(PreferredDailyValue(5000.0, garmin), selected[first])
    }

    @Test fun aRecordedZeroWinsButMissingDaysRemainUnknownAcrossTheTwentyFiveHourDay() = runBlocking {
        val days = (0L..2L).map { first.plusDays(it) }
        val values = mapOf(samsung to mapOf(first to 0.0), phone to mapOf(first to 7000.0, days[1] to 8000.0))
        val selected = HealthDailyOriginSelection.read(first, first.plusDays(3), values.keys, {}) { values[it].orEmpty() }
        assertEquals(days, selected.keys.toList())
        assertEquals(PreferredDailyValue(0.0, samsung), selected[first])
        assertEquals(PreferredDailyValue(8000.0, phone), selected[days[1]])
        assertEquals(PreferredDailyValue(null, null), selected[days[2]])
    }

    @Test fun revocationOrZoneChangeDuringAProviderCallCannotReturnAPartialSelection() = runBlocking {
        var current = true
        var reads = 0
        try {
            HealthDailyOriginSelection.read(first, first.plusDays(1), setOf(samsung, phone),
                { check(current) { "SYNTHETIC_RETIRED_READ" } }) {
                reads++; current = false; mapOf(first to 3000.0)
            }
            fail("Retired read must not return facts or diagnostic origins")
        } catch (_: IllegalStateException) { }
        assertEquals(1, reads)
    }

    @Test fun aFailedPreferredProducerDoesNotSilentlyPromoteAnUnverifiedFallback() = runBlocking {
        val calls = mutableListOf<String>()
        try {
            HealthDailyOriginSelection.read(first, first.plusDays(1), setOf(samsung, phone), {}) { origin ->
                calls += origin
                if (origin == samsung) error("SYNTHETIC_PROVIDER_FAILURE")
                mapOf(first to 7000.0)
            }
            fail("A source failure is not evidence that its day is absent")
        } catch (_: IllegalStateException) { }
        assertEquals(listOf(samsung), calls)
    }
    @Test fun aYearAndThreeFamiliesReuseOnlyTheProvenProducerAfterCheckingEveryHigherPrioritySource() = runBlocking {
        val until=first.plusDays(365)
        for((producer,beforePerWindow,afterPerWindow) in listOf(
            Triple(samsung,2,1),Triple(wear,3,2),Triple(garmin,4,3),Triple(phone,5,4))) {
            suspend fun run(reuse:Boolean):Pair<Map<Pair<String,LocalDate>,PreferredDailyValue>,Int> {
                var calls=0
                val rows=linkedMapOf<Pair<String,LocalDate>,PreferredDailyValue>()
                for(type in listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")) {
                    var end=until
                    while(end>first) {
                        val from=maxOf(first,end.minusDays(if(end==until)1 else 28))
                        val days=generateSequence(from) {it.plusDays(1)}.takeWhile {it<end}.toList()
                        suspend fun port(origin:String?):Map<LocalDate,PreferredDailyValue> {
                            calls++
                            return if(origin==null || origin==producer)days.associateWith {PreferredDailyValue(0.0,producer)} else emptyMap()
                        }
                        val discovery=port(null)
                        val selected=HealthDailyOriginSelection.read(from,end,
                            setOf(samsung,wear,garmin,producer),{},if(reuse)discovery else emptyMap()) {origin->
                            port(origin).mapValues {it.value.value}
                        }
                        selected.forEach {(day,value)->check(rows.put(type to day,value)==null)}
                        end=from
                    }
                }
                return rows to calls
            }
            val before=run(false);val after=run(true)
            assertEquals(before.first,after.first)
            assertEquals(1095,after.first.size)
            assertTrue(after.first.values.all {it==PreferredDailyValue(0.0,producer)})
            assertEquals(42*beforePerWindow,before.second)
            assertEquals(42*afterPerWindow,after.second)
        }
    }

    @Test fun incompleteMixedOrUnattributedDiscoveryMustStillQueryTheSelectedSource() = runBlocking {
        val next=first.plusDays(1)
        for(discovery in listOf(
            mapOf(first to PreferredDailyValue(10.0,samsung)),
            mapOf(first to PreferredDailyValue(10.0,samsung),next to PreferredDailyValue(null,samsung)),
            mapOf(first to PreferredDailyValue(10.0,samsung),next to PreferredDailyValue(20.0,wear)),
            mapOf(first to PreferredDailyValue(10.0,null),next to PreferredDailyValue(20.0,null)))) {
            val calls=mutableListOf<String>()
            val selected=HealthDailyOriginSelection.read(first,first.plusDays(2),setOf(samsung,wear),{},discovery) {origin->
                calls+=origin;mapOf(first to 7.0,next to 8.0)
            }
            assertEquals(listOf(samsung),calls)
            assertEquals(PreferredDailyValue(7.0,samsung),selected[first])
            assertEquals(PreferredDailyValue(8.0,samsung),selected[next])
        }
    }

    @Test fun aProvenPhoneStillCannotHideSamsungAndAReusedWindowStillChecksItsOwner() = runBlocking {
        val discovery=mapOf(first to PreferredDailyValue(9000.0,phone))
        val calls=mutableListOf<String>()
        val selected=HealthDailyOriginSelection.read(first,first.plusDays(1),setOf(samsung,wear,garmin,phone),{},discovery) {
            calls+=it;mapOf(first to 3000.0)
        }
        assertEquals(listOf(samsung),calls)
        assertEquals(PreferredDailyValue(3000.0,samsung),selected[first])
        var current=false
        try {
            HealthDailyOriginSelection.read(first,first.plusDays(1),setOf(samsung),
                {check(current)},mapOf(first to PreferredDailyValue(0.0,samsung))) {error("No filtered call expected")}
            fail("A stale discovery must not escape ownership validation")
        } catch(_:IllegalStateException) { }
    }

}
