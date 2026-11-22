package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.copilot.SelfWorld
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ChaptersProjectionTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(day: String) = LocalDate.parse(day).atTime(12,0).atZone(zone).toInstant().toEpochMilli()
    private fun activity(id:String, day:String, seconds:Long?=null) = Activity(id,"run",at(day),zone.id,
        seconds, distanceM=1000.0, sources=listOf(Source(Origin.MANUAL,"synthetic",at=at(day))))
    private fun world()=SelfWorld(listOf(activity("old","2024-05-01"),activity("new","2026-01-01",120)),
        now=at("2026-01-02"),zone=zone,anatomy=AnatomyV2.default.exercises)
    @Test fun currentYearAndNewestFirstAreRetainedIncludingAnEmptyCurrentMonth() {
        val w=world().copy(activities=listOf(activity("old","2024-05-01")))
        val actual=Chapters.Projection().update(w)
        assertEquals(listOf(2026,2025,2024),actual.years.map { it.year })
        assertEquals(0,actual.years.first().chapter.figures.activities)
        assertEquals(1,actual.years.last().chapter.figures.unknownDuration)
        assertNull(actual.years.last().chapter.figures.knownSeconds)
        assertEquals(Chapters.book(w),actual)
    }
    @Test fun unchangedHistoricalAggregatesAreReusedButNewFactsAreNotInvented() {
        val p=Chapters.Projection();val w=world();val first=p.update(w)
        val changed=w.copy(activities=w.activities+activity("later","2026-01-02",60))
        val next=p.update(changed)
        assertEquals(Chapters.book(changed),next)
        assertEquals(1,first.years.first().chapter.figures.activities)
        assertEquals(2,next.years.first().chapter.figures.activities)
        assertSame(first.years.last().chapter.bodyHighlights,next.years.last().chapter.bodyHighlights)
    }
    @Test fun historicalCorrectionDeletionAndClockZoneChangesRemainExactlyFresh() {
        val p=Chapters.Projection();val w=world();p.update(w)
        val changes=listOf(w.copy(activities=w.activities.map { if(it.id=="old")it.copy(duration=3600) else it }),
            w.copy(activities=w.activities.drop(1)),w.copy(zone=ZoneId.of("Pacific/Honolulu")),
            w.copy(now=at("2027-01-01")),w.copy(activities=emptyList()),w)
        changes.forEach { assertEquals(Chapters.book(it),p.update(it)) }
    }
    @Test fun projectionDoesNotLeakBetweenOwnersOrAnatomyAvailability() {
        val a=Chapters.Projection(); val b=Chapters.Projection();val w=world()
        assertEquals(Chapters.book(w),a.update(w))
        assertEquals(Chapters.book(w.copy(activities=emptyList())),b.update(w.copy(activities=emptyList())))
        assertEquals(Chapters.book(w.copy(anatomy=null)),a.update(w.copy(anatomy=null)))
        assertEquals(Chapters.book(w),a.update(w))
    }
    @Test fun tenThousandFactsKeepExactBooksAcrossLiveUpdatesAndReportHostOnlyTimings() {
        val method=ChaptersBenchmarkTest::class.java.getDeclaredMethod("denseWorld", Int::class.javaPrimitiveType)
        method.isAccessible=true
        val w=method.invoke(ChaptersBenchmarkTest(),10000) as SelfWorld
        val projection=Chapters.Projection()
        var start=System.nanoTime();val initial=projection.update(w);val cold=System.nanoTime()-start
        assertEquals(Chapters.book(w),initial)
        val raw=ArrayList<Long>();val reused=ArrayList<Long>()
        repeat(3) {
            start=System.nanoTime();val expected=Chapters.book(w);raw+=(System.nanoTime()-start)
            start=System.nanoTime();val actual=projection.update(w);reused+=(System.nanoTime()-start)
            assertEquals(expected,actual)
        }
        val added=w.copy(activities=w.activities+activity("new-live","2026-10-27",60))
        val corrected=added.copy(activities=added.activities.mapIndexed { i,a -> if(i==0)a.copy(duration=null,activeDuration=null) else a })
        for(next in listOf(added,corrected,corrected.copy(activities=corrected.activities.drop(1)),w))
            assertEquals(Chapters.book(next),projection.update(next))
        println("CW078 HOST_ONLY facts=10000 initial_projection_ns=$cold raw_repeat_ns=$raw projection_repeat_ns=$reused; not S21, no250ms acceptance claimed")
    }

}
