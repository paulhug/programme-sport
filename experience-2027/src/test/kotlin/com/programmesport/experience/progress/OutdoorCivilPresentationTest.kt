package com.programmesport.experience.progress

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorCivilPresentationTest {
    @Test fun journalLabelAndCalendarDayKeepDepartureDateAfterTravel() {
        val at=Instant.parse("2026-10-19T21:30:00Z").toEpochMilli()
        val a=Activity("outdoor-synthetic","walk",at,"Europe/Paris",sources=emptyList())
        val tokyo=ZoneId.of("Asia/Tokyo")
        assertEquals(LocalDate.of(2026,10,19),ActivityCivilTime.day(a,tokyo))
        assertTrue(ActivityWhen.label(a,tokyo).startsWith("19 oct. 2026 · 23:30"))
        assertTrue(ActivityWhen.label(a,tokyo).contains("heure de Paris"))
        assertFalse(ActivityWhen.label(a,tokyo).contains("Europe/Paris"))
    }
    @Test fun historicalSourceUsesDisplayZoneWithoutChangingUtcOrClaimingDepartureContext() {
        val a=Activity("outdoor-synthetic","walk",Instant.parse("2026-10-19T21:30:00Z").toEpochMilli(),"UTC",
            sources=listOf(Source(Origin.MEASURED,"Outdoor GPS","outdoor:synthetic",0)))
        val paris=ZoneId.of("Europe/Paris")
        assertTrue(ActivityWhen.label(a,paris).contains("23:30"))
        assertTrue(ActivityWhen.label(a,paris).contains("fuseau au départ inconnu"))
        assertEquals("UTC",a.zone);assertTrue(a.fieldSources.isEmpty())
        val other=a.copy(id="health",sources=emptyList())
        assertTrue(ActivityWhen.label(other,paris).contains("21:30"))
    }
}
