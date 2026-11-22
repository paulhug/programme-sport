package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ChaptersEmptyYearTest {
    private val zone=ZoneId.of("UTC")
    private fun at(day:String)=LocalDate.parse(day).atTime(12,0).atZone(zone).toInstant().toEpochMilli()
    private fun world()=SelfWorld(activities=listOf(Activity("synthetic-history","run",at("2024-05-01"),"UTC",60,
        sources=listOf(Source(Origin.MANUAL,"synthetic",at=at("2024-05-01"))))),now=at("2026-01-02"),zone=zone)

    @Test fun openingTheEmptyCurrentYearNamesTheYearRatherThanItsCurrentMonth() {
        val w=world();val book=Chapters.book(w);val year=book.month("y-2026")!!
        assertEquals(ChapterScale.YEAR,year.scale)
        assertEquals("Rien d'enregistré pour l'instant cette année.",year.emptyFr)
        assertEquals(0,year.figures.activities)
        assertTrue(year.signatures.isEmpty())
        assertEquals("Rien d'enregistré pour l'instant ce mois-ci.",book.month("m-2026-01")!!.emptyFr)
    }

    @Test fun historicalEmptyYearsKeepTheirCompletedPeriodWording() {
        val book=Chapters.book(world())
        assertEquals("Aucune activité enregistrée sur cette période.",book.month("y-2025")!!.emptyFr)
        assertEquals("Aucune activité enregistrée sur cette période.",book.month("m-2025-12")!!.emptyFr)
    }

    @Test fun crossingNewYearAndReturningRefreshesOnlyTheClockDependentReading() {
        val w=world();val projection=Chapters.Projection();val original=projection.update(w)
        assertEquals("Rien d'enregistré pour l'instant cette année.",original.month("y-2026")!!.emptyFr)
        val nextWorld=w.copy(now=at("2027-01-02"));val next=projection.update(nextWorld)
        assertEquals("Aucune activité enregistrée sur cette période.",next.month("y-2026")!!.emptyFr)
        assertEquals("Rien d'enregistré pour l'instant cette année.",next.month("y-2027")!!.emptyFr)
        assertEquals(Chapters.book(nextWorld),next)
        assertEquals(original,projection.update(w))
        assertEquals(1,next.years.sumOf { it.chapter.figures.activities })
    }
}
