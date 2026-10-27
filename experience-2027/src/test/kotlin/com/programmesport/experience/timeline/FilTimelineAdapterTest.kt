package com.programmesport.experience.timeline

import com.programmesport.FilItem
import com.programmesport.FilItemKind
import com.programmesport.SimulationTimeline
import com.programmesport.ValueStanding
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le Fil ne reçoit une projection que lorsqu'une date et une durée existent déjà. */
class FilTimelineAdapterTest {
    @Test
    fun seulesLesDureesDatéesDeviennentUnFantome() {
        val monday = LocalDate.of(2026, 11, 2)
        val reading = SimulationTimeline(
            "bras", "Europe/Paris",
            listOf(
                item("cours", FilItemKind.DATED_ENGAGEMENT, monday, "run", 60.0, ghost = true),
                item("complement", FilItemKind.DATED_COMPLEMENTARY, monday.plusDays(1), "swim", 24.0, ghost = true),
                item("conditionnelle", FilItemKind.CONDITIONAL_PROPOSAL, null, "run", 37.0, ghost = false),
                item("echeance", FilItemKind.GOAL_DATE, monday.plusDays(40), null, null, ghost = false),
                item("restriction", FilItemKind.TEMPORARY_RESTRICTION, monday.plusDays(14), null, null, ghost = false),
                item("voyage", FilItemKind.UNAVAILABILITY, monday, "unavailable", 480.0, ghost = false),
                item("budget", FilItemKind.AVAILABILITY, null, null, null, ghost = false),
                item("horizon", FilItemKind.UNKNOWN_HORIZON, null, null, null, ghost = false),
            ),
        )
        val projections = FilTimelineAdapter.projections(reading)
        assertEquals(2, projections.size)
        assertEquals(monday, projections[0].day)
        assertEquals(Lane.RUN, projections[0].lane)
        assertEquals(60.0, projections[0].low, 0.0)
        assertEquals(projections[0].low, projections[0].high, 0.0)
        assertEquals(Lane.SWIM, projections[1].lane)
        assertTrue(projections.none { it.labelFr == "conditionnelle" || it.labelFr == "voyage" || it.labelFr == "echeance" })
        assertTrue(FilTimelineAdapter.missingForDisplayFr.any { it.contains("liste de cinq") })
    }

    private fun item(label: String, kind: FilItemKind, day: LocalDate?, sport: String?, minutes: Double?, ghost: Boolean) = FilItem(
        id = label, kind = kind, standing = ValueStanding.EXACT_CALCULATION, day = day, sport = sport,
        labelFr = label, low = minutes, high = minutes, unit = if (minutes == null) null else "min",
        methodFr = "épreuve", limitsFr = "épreuve", origin = "épreuve", ghostOnFil = ghost,
    )
}
