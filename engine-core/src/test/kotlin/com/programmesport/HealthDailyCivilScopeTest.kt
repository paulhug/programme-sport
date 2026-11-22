package com.programmesport

import com.programmesport.healtharchive.HealthConnectDailyTotal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class HealthDailyCivilScopeTest {
    private val paris=ZoneId.of("Europe/Paris")
    private val ny=ZoneId.of("America/New_York")
    private val day=LocalDate.of(2026,10,25)
    private fun row(zone:ZoneId=paris,on:LocalDate=day,value:Double?=0.0,type:String="StepsRecord")=
        HealthConnectDailyTotal(type,on.toString(),zone.id,value,if(type=="StepsRecord")"count" else "m","2026-11-01T12:00:00Z")
    private fun window(zone:ZoneId=paris,from:LocalDate=day,until:LocalDate=from.plusDays(1))=
        HealthDailyCivilScope.Window(from,until,zone)
    @Test fun aCivilDayTotalNeverMovesIntoAnotherZoneEvenWhenTheDateTextMatches() {
        val received=row()
        assertEquals(day,HealthDailyCivilScope.measurementDay(received,window()))
        assertNull(HealthDailyCivilScope.measurementDay(received,window(ny)))
        assertFalse(HealthDailyCivilScope.covers(listOf(received),"StepsRecord",window(ny)))
        assertEquals(day.minusDays(1),day.atStartOfDay(paris).toInstant().atZone(ny).toLocalDate())
    }
    @Test fun aRealZeroIsKnownButNullAndMissingValuesHaveNoMeasurementDate() {
        assertEquals(day,HealthDailyCivilScope.measurementDay(row(value=0.0),window()))
        assertNull(HealthDailyCivilScope.measurementDay(row(value=null),window()))
        assertTrue(HealthDailyCivilScope.covers(listOf(row(value=null)),"StepsRecord",window()))
        assertFalse(HealthDailyCivilScope.covers(emptyList(),"StepsRecord",window()))
    }
    @Test fun completeCoverageRequiresEveryUniqueLocalDayOfTheSameFamilyAndScope() {
        val range=window(until=day.plusDays(3))
        val complete=(0L..2L).map {row(on=day.plusDays(it))}
        assertTrue(HealthDailyCivilScope.covers(complete,"StepsRecord",range))
        assertFalse(HealthDailyCivilScope.covers(complete.dropLast(1),"StepsRecord",range))
        assertFalse(HealthDailyCivilScope.covers(listOf(complete[0],complete[0],complete[2]),"StepsRecord",range))
        assertFalse(HealthDailyCivilScope.covers(complete,"DistanceRecord",range))
        assertFalse(HealthDailyCivilScope.covers(complete,"StepsRecord",range.copy(zone=ny)))
    }
    @Test fun exclusiveMidnightAndBothDstTransitionsRemainCalendarDaysRatherThanTwentyFourHourBuckets() {
        for((date,hours) in listOf(LocalDate.of(2026,3,29) to 23L,day to 25L)) {
            val range=window(from=date)
            assertEquals(1L,range.days)
            assertEquals(hours,Duration.between(date.atStartOfDay(paris),date.plusDays(1).atStartOfDay(paris)).toHours())
            assertTrue(HealthDailyCivilScope.contains(row(on=date),range))
            assertFalse(HealthDailyCivilScope.contains(row(on=date.plusDays(1)),range))
            assertFalse(HealthDailyCivilScope.contains(row(on=date.minusDays(1)),range))
        }
    }
    @Test fun fixedOffsetAliasesShareTheExistingCacheScopeButNamedZonesAreNotMergedByTodaysOffset() {
        assertTrue(HealthDailyCivilScope.sameZone(ZoneId.of("UTC"),ZoneId.of("Etc/UTC")))
        assertTrue(HealthDailyCivilScope.sameZone(ZoneId.of("GMT+01:00"),ZoneId.of("+01:00")))
        assertFalse(HealthDailyCivilScope.sameZone(paris,ZoneId.of("Europe/Brussels")))
        assertFalse(HealthDailyCivilScope.sameZone(paris,ZoneId.of("+01:00")))
    }
    @Test fun aReadLeaseRejectsZoneSourceOrPresentationChangesAndAcceptsAnUnchangedHistoricalWindow() {
        val lease=HealthDailyCivilScope.ReadLease(paris,7,4)
        assertTrue(lease.current(paris,7,4))
        assertFalse(lease.current(ny,7,4))
        assertFalse(lease.current(paris,8,4))
        assertFalse(lease.current(paris,7,5))
    }
}
