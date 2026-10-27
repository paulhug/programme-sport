package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chaque restriction connue du moteur, sur le filtre P8.
 * Les séances viennent du planning ou du Coach ; aucune n'est substituée.
 */
class SelfModelERestrictionsTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val sunday = at("2026-11-08", "10:00")

    @Test fun predicatsIdentiquesAuMoteurPlusLeSquatProfond() {
        val now = 1_000L
        val squat = exercise("squat")
        val back = exercise("back_squat")
        val run = exercise("run")
        val box = exercise("box_squat")
        val split = exercise("split_squat")
        val pistol = exercise("pistol")
        val bench = exercise("bench")
        val overhead = pack.exercises.first { it.overhead && !RestrictionGate.isDeepSquat(it.id) }
        assertTrue(RestrictionGate.DEEP_SQUAT_IDS.containsAll(listOf("squat", "back_squat", "front_squat", "goblet_squat", "pistol")))
        assertFalse(RestrictionGate.isDeepSquat("box_squat"))
        assertFalse(RestrictionGate.isDeepSquat("split_squat"))
        assertFalse(BodyLocation.affects("genou", bench.zones))
        assertTrue(BodyLocation.affects("genou", back.zones))
        assertEquals(listOf("no_deep_squat"), hit(setOf("no_deep_squat"), squat, now))
        assertEquals(listOf("no_deep_squat"), hit(setOf("no_deep_squat"), back, now))
        assertEquals(listOf("no_deep_squat"), hit(setOf("no_deep_squat"), pistol, now))
        assertEquals(emptyList<String>(), hit(setOf("no_deep_squat"), run, now))
        assertEquals(emptyList<String>(), hit(setOf("no_deep_squat"), box, now))
        assertEquals(emptyList<String>(), hit(setOf("no_deep_squat"), split, now))
        assertEquals(listOf("no_run"), hit(setOf("no_run"), run, now))
        assertEquals(emptyList<String>(), hit(setOf("no_run"), squat, now))
        assertEquals(listOf("no_run"), RestrictionGate.matching(step("run"), null, pain(setOf("no_run")), now))
        assertEquals(listOf("no_impact"), hit(setOf("no_impact"), run, now))
        assertEquals(emptyList<String>(), hit(setOf("no_impact"), squat, now))
        assertEquals(listOf("no_heavy"), hit(setOf("no_heavy"), squat, now, hard = true))
        assertEquals(emptyList<String>(), hit(setOf("no_heavy"), squat, now, hard = false))
        assertEquals(listOf("no_overhead"), hit(setOf("no_overhead"), overhead, now))
        assertEquals(emptyList<String>(), hit(setOf("no_overhead"), squat, now))
        assertEquals(listOf("zone"), hit(setOf("zone"), back, now))
        assertEquals(emptyList<String>(), hit(setOf("zone"), bench, now))
        assertEquals(emptyList<String>(), hit(setOf("no_deep_squat"), squat, now, status = "resolved"))
        assertEquals(emptyList<String>(), hit(setOf("no_deep_squat"), squat, now, until = 500L))
        assertEquals(emptyList<String>(), hit(setOf("no_kipping"), squat, now))
        assertEquals(listOf("no_kipping"), RestrictionGate.unmapped(listOf("no_run", "no_kipping")))
        val reception = RestrictionGate.SESSION_ACTION_SAFETY_RECEPTION
        assertTrue(reception.contains("(\"zone\" in p.rules && BodyLocation.affects(p.zone, e.zones))"))
        assertTrue(reception.contains("(\"no_run\" in p.rules && e.type == \"run\")"))
        assertTrue(reception.contains("(\"no_impact\" in p.rules && e.impact)"))
        assertTrue(reception.contains("(\"no_heavy\" in p.rules && step.hard)"))
        assertTrue(reception.contains("(\"no_overhead\" in p.rules && e.overhead)"))
        assertTrue(reception.contains("(\"no_deep_squat\" in p.rules && RestrictionGate.isDeepSquat(e.id))"))
        assertFalse(reception.contains("step.load"))
    }

    @Test fun apercuCiteChaqueRestrictionEtGardeLaChargePlanifiee() {
        val deep = preview(setOf("no_deep_squat"), "squat")
        assertEquals(listOf("no_deep_squat"), deep.loads.single().incompatibleRules)
        assertEquals("PLANNED_TARGET", deep.loads.single().origin)
        assertNull(deep.loads.single().kilograms)
        assertTrue(deep.loads.single().bodyweight)
        assertFalse(deep.compatible)

        val run = preview(setOf("no_run"), "run")
        assertEquals(listOf("no_run"), run.incompatibleRules)
        val impact = preview(setOf("no_impact"), "run")
        assertEquals(listOf("no_impact"), impact.incompatibleRules)
        val overhead = pack.exercises.first { it.overhead && !RestrictionGate.isDeepSquat(it.id) }
        val above = preview(setOf("no_overhead"), overhead.id)
        assertEquals(listOf("no_overhead"), above.incompatibleRules)
        assertEquals("PLANNED_TARGET", above.loads.single().origin)

        val light = preview(setOf("no_heavy"), "back_squat", kind = LoadKind.BAR_TOTAL, kg = 70.0, tare = 20.0)
        assertTrue(light.loads.single().incompatibleRules.isEmpty())
        assertEquals(70.0, light.loads.single().kilograms)
        assertTrue(light.compatible)
        val hard = preview(setOf("no_heavy"), "back_squat", hard = true, kind = LoadKind.BAR_TOTAL, kg = 70.0, tare = 20.0)
        assertEquals(listOf("no_heavy"), hard.incompatibleRules)
        assertEquals(70.0, hard.loads.single().kilograms)
        assertEquals("PLANNED_TARGET", hard.loads.single().origin)

        val zone = preview(setOf("zone"), "back_squat", kind = LoadKind.BAR_TOTAL, kg = 70.0, tare = 20.0)
        assertEquals(listOf("zone"), zone.incompatibleRules)
        assertEquals(70.0, zone.loads.single().kilograms)
        val bench = preview(setOf("zone"), "bench", kind = LoadKind.BAR_TOTAL, kg = 40.0, tare = 20.0)
        assertTrue(bench.loads.single().incompatibleRules.isEmpty())
        assertEquals(40.0, bench.loads.single().kilograms)

        val resolved = preview(setOf("no_deep_squat"), "squat", status = "resolved")
        assertTrue(resolved.compatible)
        assertTrue(resolved.loads.single().incompatibleRules.isEmpty())
        val closed = preview(setOf("no_deep_squat"), "squat", until = sunday - 1)
        assertTrue(closed.compatible)

        val unknown = preview(setOf("no_kipping"), "pushup")
        assertTrue(unknown.compatible)
        assertEquals(listOf("no_kipping"), unknown.unmappedRules)
        assertTrue(unknown.whyFr.contains("non interprétée"))
        assertTrue(unknown.loads.single().incompatibleRules.isEmpty())
    }

    @Test fun zoneEtSignalDAlerteSurLaProposition() {
        val zoneJournal = SelfJournal(
            Input(
                emptyList(), emptyList(),
                listOf(Pain("genou", "genou", "droit", 2, 0L, "squat", setOf("zone"))),
                emptyList(),
                Settings(timeZoneId = "Europe/Paris"),
            ),
        )
        val zoned = SelfModel.sundayChapter(pack, zoneJournal, sunday)
        assertTrue(zoned.proposal.sessions.flatMap { it.loads }.none { load ->
            val exercise = pack.exercises.find { it.id == load.exerciseId }
            exercise != null && BodyLocation.affects("genou", exercise.zones)
        })
        assertTrue(zoned.proposal.excluded.all { "zone" in it.rules && it.whyFr.contains("zone") })
        assertFalse(zoned.proposal.writes)

        val alert = SelfJournal(
            Input(
                emptyList(), emptyList(),
                listOf(Pain("alerte", "thorax", "central", 5, 0L, "douleur", emptySet(), redFlag = true)),
                emptyList(),
                Settings(timeZoneId = "Europe/Paris"),
            ),
        )
        val chapter = SelfModel.sundayChapter(pack, alert, sunday)
        assertTrue(chapter.proposal.sessions.isEmpty())
        assertTrue(chapter.proposal.excluded.isEmpty())
        assertTrue(chapter.proposal.emptyReasonFr!!.contains("alerte"))
        assertTrue(chapter.week.readings.any { it.kind == WeekReadingKind.ACTIVE_RESTRICTION && it.proseFr.contains("alerte") })
        assertFalse(chapter.writes)
    }

    private fun hit(
        rules: Set<String>,
        exercise: Exercise,
        now: Long,
        hard: Boolean = false,
        status: String = "active",
        until: Long? = null,
    ) = RestrictionGate.matching(step(exercise.id, hard), exercise, pain(rules, status, until), now)

    private fun preview(
        rules: Set<String>,
        exerciseId: String,
        hard: Boolean = false,
        kind: LoadKind = LoadKind.BODYWEIGHT,
        kg: Double? = null,
        tare: Double? = null,
        status: String = "active",
        until: Long? = null,
        zone: String = "genou",
    ): TomorrowPreview {
        val load = if (kind == LoadKind.BAR_TOTAL) Load(kind, kg, "bar20", tare) else Load(kind, kg)
        val activity = Activity(
            id = "next", sport = "strength", at = sunday + 3_600_000L, zone = "Europe/Paris", duration = 1_800,
            sources = listOf(Source(Origin.MANUAL, "synthétique", "next", 0, SourceDataDomain.USER_FILE)),
            state = ActivityState.PLANNED,
            targets = listOf(Step("st", exerciseId, Block.MAIN, 3, reps = 8, load = load, rest = 60, instruction = "Consigne.", purpose = "Test.", hard = hard)),
        )
        val journal = SelfJournal(Input(listOf(activity), emptyList(), listOf(pain(rules, status, until, zone)), emptyList(), Settings(timeZoneId = "Europe/Paris")))
        return SelfModel.tomorrowPreview(pack, journal, sunday)
    }

    private fun pain(rules: Set<String>, status: String = "active", until: Long? = null, zone: String = "genou", redFlag: Boolean = false) =
        Pain("p", zone, "droit", 2, 0L, "test", rules, status = status, redFlag = redFlag, until = until)

    private fun step(exerciseId: String, hard: Boolean = false) =
        Step("s", exerciseId, Block.MAIN, 1, reps = 5, load = Load(LoadKind.BODYWEIGHT), rest = 30, instruction = "i", purpose = "p", hard = hard)

    private fun exercise(id: String) = pack.exercises.first { it.id == id }

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()
}
