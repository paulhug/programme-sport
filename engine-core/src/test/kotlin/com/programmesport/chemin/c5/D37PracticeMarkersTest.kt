package com.programmesport.chemin.c5

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class D37PracticeMarkersTest {
    @Test fun readsTheActualTwoEngineMarkersWithoutReinterpretingTheirDoseOrOriginalIdentity() {
        val pack = ContentPack.load()
        val now = Instant.parse("2026-11-02T10:00:00Z").toEpochMilli()
        val journal = SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
            Settings(timeZoneId = "UTC", easyPace = 390)))
        val base = requireNotNull(D37ExistingEasyOuting.from(RunSessionsOnDemand.explain(pack, journal.input, emptyList(), now,
            RunSessionsOnDemand.Kind.EASY, 45)))
        val original = base.plan.steps.single { it.block == Block.MAIN }
        val descent = RunSessionsOnDemand.technicalDescent(base, journal, now, TechnicalDescent.Request(now + 3600000, "UTC",
            original.id, "SYNTHETIC-route", true, true, true, TechnicalDescent.TerrainStage.DRY_ROLLING, true, false)).plan!!
        val technical = D37PracticeMarkers.read(descent.steps.single { it.block == Block.MAIN }.id)!!
        assertEquals(D37PracticeMarkers.Kind.TECHNICAL_DESCENT, technical.kind)
        assertEquals(original.id, technical.originalStepId)
        assertNull(technical.nightOf)
        assertEquals(TechnicalDescent.TerrainStage.DRY_ROLLING, technical.terrainStage)
        val day = LocalDate.of(2026, 11, 2)
        val night = RunSessionsOnDemand.nightRehearsal(base, journal, now, NightRehearsal.Request(now + 3600000, "UTC",
            "SYNTHETIC-route", day, true, NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN)).plan!!
        val marker = D37PracticeMarkers.read(night.steps.single { it.block == Block.MAIN }.id)!!
        assertEquals(D37PracticeMarkers.Kind.NIGHT_REHEARSAL, marker.kind)
        assertEquals(original.id, marker.originalStepId)
        assertEquals(day, marker.nightOf)
        assertEquals(original.seconds, night.steps.single { it.block == Block.MAIN }.seconds)
        val slash = D37PracticeMarkers.read("d37-night-v1/2026-11-02/engine/original-step")!!
        assertEquals("engine/original-step", slash.originalStepId)
    }

    @Test fun unknownVersionsMissingOrNestedIdentitiesAndMalformedDatesAreNeverDecoded() {
        listOf("ordinary-legacy-step", "d37-technical-v2/step", "d37-night-v2/2026-11-02/step",
            "d37-technical-v1/", "d37-technical-v1/unknown/step", "d37-night-v1/2026-11-02/", "d37-night-v1/not-a-date/step",
            "d37-night-v1/2026-02-30/step", "d37-technical-v1/dry_rolling/d37-night-v1/2026-11-02/step",
            "d37-night-v1/2026-11-02/d37-technical-v1/dry_rolling/step", "d37-technical-v1/dry_rolling/control\nstep").forEach {
            assertNull(it, D37PracticeMarkers.read(it))
        }
    }
}
