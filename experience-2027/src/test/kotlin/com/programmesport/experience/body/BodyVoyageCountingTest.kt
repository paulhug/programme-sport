package com.programmesport.experience.body

import com.programmesport.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.*
import org.junit.Assert.*
import org.junit.Test

/** Work counters compare the former repeated-window count with the actual new single-pass
 * counter. No latency/phone/RAM measurements or retained journal cache. */
class BodyVoyageCountingTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val today=LocalDate.of(2026,11,13)
    private val now=today.atTime(12,0).atZone(zone).toInstant().toEpochMilli()
    private val plan=Plan("SYNTHETIC-plan","SYNTHETIC session","strength",emptyList())
    private fun at(day:LocalDate,hour:Int=12)=day.atTime(hour,0).atZone(zone).toInstant().toEpochMilli()
    private fun row(id:String,day:LocalDate)=SetResult(id,"SYNTHETIC-step","pushup",Block.MAIN,1,at(day),
        Load(LoadKind.BODYWEIGHT),reps=8)
    private fun session(id:String,start:LocalDate,rows:List<SetResult>,complete:Boolean=true)=Session(id,plan,at(start),null,
        actual=rows,finished=if(complete)at(start)+60_000 else null)
    private fun activity(id:String,day:LocalDate,observed:Boolean=true)=Activity(id,"run",at(day),zone.id,
        sources=emptyList(),state=if(observed)ActivityState.COMPLETED else ActivityState.PLANNED)
    private fun world(sessions:List<Session> = emptyList(),activities:List<Activity> = emptyList(),pains:List<Pain> = emptyList())=
        SelfWorld(sessions=sessions,activities=activities,pains=pains,now=now,zone=zone)
    private fun assertOriginalCounts(w:SelfWorld,unit:VoyageUnit):List<VoyagePeriod> {
        val periods=BodyVoyage.periods(w,unit)
        val dates=w.sessions.filter {it.finished!=null}.flatMap {it.actual.map {row->w.day(row.at)}}
        val facts=w.facts.map {w.day(it.at)}
        periods.forEach {period->
            assertEquals(dates.count {period.window.contains(it)},period.sets)
            assertEquals(facts.count {period.window.contains(it)},period.activities)
        }
        return periods
    }
    @Test fun finishedSetsObservedFactsFutureDaysAndCurrentPartialMonthKeepExactOldCounts() {
        val start=LocalDate.of(2026,9,1)
        val w=world(listOf(session("done",start,listOf(row("s1",start),row("s2",LocalDate.of(2026,10,25)),
            row("s3",today),row("future",today.plusDays(1)))),
            session("unfinished",start,listOf(row("not-complete",start)),complete=false)),
            listOf(activity("observed",start),activity("today",today),activity("planned",start,false),
                activity("future",today.plusDays(1))))
        val months=assertOriginalCounts(w,VoyageUnit.MONTH)
        assertEquals(listOf("M:2026-09","M:2026-10","M:2026-11"),months.map {it.key})
        assertEquals(listOf(1,1,1),months.map {it.sets});assertEquals(listOf(1,0,1),months.map {it.activities})
        assertEquals(today.plusDays(1),months.last().window.until)
        val years=assertOriginalCounts(w,VoyageUnit.YEAR)
        assertEquals(3,years.single().sets);assertEquals(2,years.single().activities)
    }
    @Test fun monthCapDoesNotDiscardOldYearsOrCountEarlierRowsInTheFirstDisplayedMonth() {
        val old=LocalDate.of(2010,2,1);val visible=YearMonth.from(today).minusMonths(119).atDay(1)
        val w=world(listOf(session("long-history",old,listOf(row("old",old),row("before-cap",visible.minusDays(1)),
            row("at-cap",visible),row("today",today)))))
        val months=assertOriginalCounts(w,VoyageUnit.MONTH)
        assertEquals(120,months.size);assertEquals(visible,months.first().window.from)
        assertEquals(2,months.sumOf {it.sets})
        val years=assertOriginalCounts(w,VoyageUnit.YEAR)
        assertEquals("Y:2010",years.first().key);assertEquals(4,years.sumOf {it.sets})
    }
    @Test fun civilMonthMembershipUsesWorldZoneAcrossDstAndUtcBoundary() {
        val march=LocalDate.of(2026,3,1)
        val instant=Instant.parse("2026-03-31T22:30:00Z").toEpochMilli() // 1 April in Paris.
        val w=world(listOf(session("dst",march,listOf(row("boundary",march).copy(at=instant)))))
        val paris=assertOriginalCounts(w,VoyageUnit.MONTH)
        assertEquals(0,paris.single {it.key=="M:2026-03"}.sets)
        assertEquals(1,paris.single {it.key=="M:2026-04"}.sets)
        val utc=assertOriginalCounts(w.copy(zone=ZoneOffset.UTC),VoyageUnit.MONTH)
        assertEquals(1,utc.single {it.key=="M:2026-03"}.sets)
    }
    @Test fun theActualCounterConsumesEachDateOnceInsteadOfOncePerDisplayedPeriod() {
        val first=YearMonth.from(today).minusMonths(119).atDay(1);val end=YearMonth.from(today).plusMonths(1).atDay(1)
        val dates=List(1001) {first.plusMonths((it%120).toLong()).plusDays(5)}
        var before=0L
        val reference=(0 until 120).map {month->
            val a=first.plusMonths(month.toLong());val b=a.plusMonths(1)
            dates.count {before++;it>=a && it<b}
        }
        var after=0L
        val actual=BodyVoyage.countDays(dates.asSequence().onEach {after++},VoyageUnit.MONTH,first,end)
        val expected=reference.withIndex().associate {(index,count)->
            val day=first.plusMonths(index.toLong());(day.year.toLong()*12+day.monthValue-1) to count
        }
        assertEquals(expected,actual)
        assertEquals(120_120L,before);assertEquals(1001L,after)
    }
    @Test fun fiveHundredThousandSyntheticDatesStaySinglePassAndAtMost120Buckets() {
        val first=YearMonth.from(today).minusMonths(119).atDay(1);var visits=0
        val source=sequence {repeat(525_653) {index->visits++;yield(first.plusMonths((index%120).toLong()).plusDays(5))}}
        val counts=BodyVoyage.countDays(source,VoyageUnit.MONTH,first,today.plusDays(1))
        assertEquals(525_653,visits);assertEquals(525_653,counts.values.sum());assertEquals(120,counts.size)
    }
    @Test fun emptyAndFutureOnlyWorldsDoNotInventPeriodsOrKnownCounts() {
        assertTrue(BodyVoyage.periods(world(),VoyageUnit.MONTH).isEmpty())
        assertTrue(BodyVoyage.periods(world(),VoyageUnit.YEAR).isEmpty())
        val future=today.plusYears(1)
        val w=world(listOf(session("future",future,listOf(row("future-row",future)))))
        assertTrue(BodyVoyage.periods(w,VoyageUnit.MONTH).isEmpty())
        assertTrue(BodyVoyage.periods(w,VoyageUnit.YEAR).isEmpty())
    }
}
