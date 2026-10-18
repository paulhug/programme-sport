package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlanningDstBoundaryTest {
    @Test fun anUnconfirmedDstHourCannotBeDisplayedAsAConfirmedLocalCourse() {
        val zone = ZoneId.of("Europe/Paris")
        val now = LocalDate.of(2026, 10, 25).atStartOfDay(zone).toInstant().toEpochMilli()
        val course = SportEngagement("fixture", "SYNTHETIC", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = now, startMinute = 1080, minutes = 60, zoneId = zone.id)
        val entry = Entry("fixture-entry", course.id, "sport_engagement", now, now, "UTC",
            Codec.json.encodeToString(SportEngagement.serializer(), course))
        val pack = ContentPack.load()
        val snapshot = SportJournalSnapshot.fromCurrent(pack, listOf(entry))
        // Contre-épreuve du garde d'intégration. Après correction Mistral, qualifier l'heure exacte puis garder le garde.
        val error = assertThrows(IllegalArgumentException::class.java) { SportPlanningBinding.input(pack, snapshot, now, zone.id) }
        assertEquals(SportPlanningBinding.DST_REFUSAL, error.message)
        assertEquals(listOf(course), snapshot.engagements)
        assertTrue(snapshot.input.activities.isEmpty())
    }
}
