package com.programmesport.experience.outdoor

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ce que l'accueil, la frise et le carnet disent au premier regard : seulement des états déclarés et des comptes. */
class OutdoorUniverseScenes2027Test {
    private fun exp(vararg statuses: DayStatus, updated: Long = 1): Expedition {
        var e = (Expedition2027.create("Tour", ExpeditionKind.TREK, statuses.size, 1) as ExpeditionResult.Ok).expedition
        statuses.forEachIndexed { i, s -> e = (Expedition2027.setStatus(e, e.days[i].id, s, 2) as ExpeditionResult.Ok).expedition }
        return e.copy(updatedAt = updated)
    }

    @Test fun thePhaseComesOnlyFromTheDeclaredDayStatuses() {
        assertEquals(ExpeditionPhase.PREPARATION, OutdoorUniverseScenes2027.phase(exp(DayStatus.PLANNED, DayStatus.PLANNED)))
        assertEquals(ExpeditionPhase.ONGOING, OutdoorUniverseScenes2027.phase(exp(DayStatus.DONE, DayStatus.PLANNED)))
        assertEquals(ExpeditionPhase.ONGOING, OutdoorUniverseScenes2027.phase(exp(DayStatus.STARTED)))
        assertEquals(ExpeditionPhase.ENDED, OutdoorUniverseScenes2027.phase(exp(DayStatus.DONE, DayStatus.SKIPPED, DayStatus.INTERRUPTED)))
    }

    @Test fun theCardCountsDaysAndNamesTheNextOneWithoutInventingDistances() {
        val c = OutdoorUniverseScenes2027.card(exp(DayStatus.DONE, DayStatus.STARTED, DayStatus.PLANNED, DayStatus.PLANNED))
        assertEquals("1 réalisée · 1 commencée · 2 prévues", c.progressFr)
        assertEquals("En cours : journée 2 · Journée 2", c.nextFr)
        assertEquals("0 journées sur 4 avec un parcours", c.routesFr)
        assertNull(OutdoorUniverseScenes2027.card(exp(DayStatus.DONE)).nextFr)
    }

    @Test fun homeGroupsOngoingThenPreparingThenMemories() {
        val home = OutdoorUniverseScenes2027.home(listOf(exp(DayStatus.DONE, updated = 3), exp(DayStatus.PLANNED, updated = 5), exp(DayStatus.STARTED, DayStatus.PLANNED, updated = 4)))
        assertEquals(1, home.ongoing.size); assertEquals(1, home.preparing.size); assertEquals(1, home.ended.size)
        assertTrue(OutdoorUniverseScenes2027.home(emptyList()).isEmpty)
    }

    @Test fun theJournalIsGroupedByMonthInTheGivenZoneAndUndatedLinesStayAtTheEnd() {
        fun line(key: String, at: Long?) = TimelineLine(key, key, at, null, null, false, null, null, null, 0, 0, "")
        // 31 octobre 2026 23 h 30 UTC = 1er novembre à Paris.
        val months = OutdoorUniverseScenes2027.months(listOf(line("a", 1793489400000), line("b", 1790000000000), line("c", null)), ZoneId.of("Europe/Paris"))
        assertEquals(listOf("Novembre 2026", "Septembre 2026", "Date inconnue"), months.map { it.titleFr })
    }

    @Test fun theReliefLegendSaysOnlyTheReceivedExtremes() {
        val v = { z: Double -> TerrainVertex(0, "p", 0, null, 0.0, 0.0, z, 0.0, 0.0) }
        val model = TerrainModel(emptyList(), listOf(v(1400.4), v(1953.0)), emptyList(), true, "", emptyList(), emptyList(), false)
        val legend = OutdoorUniverseScenes2027.legend(model)!!
        assertEquals(1400, legend.minM); assertEquals(1953, legend.maxM)
        assertEquals("Altitudes reçues : 1 400 m à 1 953 m. Les zones sans altitude restent vides.", legend.textFr)
        assertNull(OutdoorUniverseScenes2027.legend(model.copy(vertices = emptyList())))
    }

    @Test fun gearIsACountNeverASufficiency() {
        var e = exp(DayStatus.PLANNED)
        assertEquals("Aucun objet déclaré. Une liste ne serait de toute façon pas suffisante.", OutdoorUniverseScenes2027.gearFr(e))
        e = (Expedition2027.addGear(e, GearSlot.WATER, "Filtre", 3) as ExpeditionResult.Ok).expedition
        assertEquals("0 pris sur 1. Cette liste n'est pas suffisante.", OutdoorUniverseScenes2027.gearFr(e))
    }

    @Test fun theRoadbookHeadIsTheFirstThreeLinesAndTheBodyTheRest() {
        val e = exp(DayStatus.DONE)
        val d = Expedition2027.roadbook(e, emptyMap()) { OfflineHint.ABSENT }.days.single()
        assertEquals(d.lines, d.headFr + d.bodyFr)
        assertEquals("État : Réalisée.", d.headFr.first())
        assertEquals(DayStatus.DONE, d.status)
    }
}
