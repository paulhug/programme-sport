package com.programmesport.experience.chapters

import com.programmesport.Activity
import com.programmesport.Origin
import com.programmesport.Source
import com.programmesport.experience.copilot.SelfWorld
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** A real timezone rollback can move the local day across a month boundary. */
class ChaptersIntegrationEquivalenceTest {
    @Test fun aMidnightRollbackKeepsEveryFactInItsOriginalLocalMonth() {
        val zone = ZoneId.of("America/Goose_Bay")
        val times = listOf("2009-11-01T02:50:00Z", "2009-11-01T03:00:00Z",
            "2009-11-01T03:30:00Z", "2009-11-01T04:30:00Z")
        val facts = times.mapIndexed { i, value ->
            val t = Instant.parse(value).toEpochMilli()
            Activity("SYNTHETIC-$i", "run", t, zone.id, 1800, (i + 1) * 1000.0,
                sources = listOf(Source(Origin.MEASURED, "SYNTHETIC", at = t)))
        }
        val world = SelfWorld(facts, now = Instant.parse("2009-11-15T12:00:00Z").toEpochMilli(), zone = zone)
        assertEquals(listOf("2009-10-31", "2009-11-01", "2009-10-31", "2009-11-01"),
            facts.map { world.day(it.at).toString() })
        assertEquals(ReferenceChapters.book(world), Chapters.book(world))
    }
}
