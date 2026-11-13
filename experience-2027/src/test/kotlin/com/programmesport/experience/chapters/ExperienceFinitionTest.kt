package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.body.BodyLayer
import com.programmesport.experience.body.BodyVoyage
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.body.VoyageUnit
import com.programmesport.experience.copilot.*
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineEvent
import com.programmesport.experience.timeline.TimelineRef
import com.programmesport.experience.today.SkyMoment
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/** Mur des records, voyage du Corps, séance de demain, orbe-humeur et ciel du moment : seulement des faits du journal. */
class ExperienceFinitionTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private fun nowAt(h: Int) = today.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun at(d: LocalDate, h: Int = 18) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))
    private val anatomy = AnatomyV2.default.exercises
    private val ex = anatomy.exerciseIds.sorted().first { anatomy[it]!!.muscles.containsValue(MuscleRole.PRIMARY) }

    private fun session(id: String, d: LocalDate, kg: Double, kind: LoadKind = LoadKind.BAR_TOTAL, exercise: String = ex): Pair<Session, Activity> {
        val t = at(d)
        val sets = (1..2).map { SetResult("$id-$it", "st", exercise, Block.MAIN, it, t + it * 60_000L, Load(kind, kg), reps = 5, techniqueOk = true) }
        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", exercise, Block.MAIN, 2, 5, rest = 90, instruction = "", purpose = "")))
        return Session(id, plan, t, null, actual = sets, finished = t + 1_800_000) to Activity(id, "strength", t, zone.id, 1800, sources = src(t), sets = sets)
    }
    private fun run(id: String, d: LocalDate, km: Double) = Activity(id, "run", at(d), zone.id, 2400, km * 1000, sources = src(at(d)))
    private fun world(acts: List<Activity> = emptyList(), sessions: List<Session> = emptyList(), tests: List<TestResult> = emptyList(),
        future: List<TimelineEvent> = emptyList(), plans: Map<String, Plan> = emptyMap(), pains: List<Pain> = emptyList(), hour: Int = 12, pack: Pack? = null) =
        SelfWorld(acts, sessions, emptyList(), tests, pains, pack = pack, anatomy = anatomy, future = future, now = nowAt(hour), zone = zone, plans = plans)
    private fun proposed(d: LocalDate, planId: String?, h: Int = 18, nature: Nature = Nature.PROPOSED) =
        TimelineEvent("e-$d-$nature", nature, at(d, h), d, null, "Force · haut du corps", "45 min", "Coach · proposition",
            if (nature == Nature.PROPOSED) TimelineRef.ProposalRef(planId, true) else TimelineRef.PlannedRef("eng"))

    // ── Mur des records ──

    @Test fun aFirstValueIsAReferenceNeverARecordAndDifferentLoadKindsAreNeverCompared() {
        val a = session("a", today.minusDays(40), 60.0)
        val b = session("b", today.minusDays(30), 70.0)
        val c = session("c", today.minusDays(20), 65.0)
        // Même exercice en haltères par main : une autre ligne, et une seule valeur, donc aucun record.
        val d = session("d", today.minusDays(10), 30.0, LoadKind.PAIR)
        val wall = RecordsWall.scene(world(listOf(a, b, c, d).map { it.second }, listOf(a, b, c, d).map { it.first }))
        val r = wall.records.single()
        assertEquals(RecordFamily.LOAD, r.family)
        assertEquals("70", r.valueFr); assertEquals("kg", r.unitFr); assertEquals(today.minusDays(30), r.day)
        assertEquals(listOf(60.0, 70.0), r.history.map { it.value })
        assertEquals("b", r.sessionId)
        assertTrue(r.node is SelfNode.SetRecord)
        assertTrue(r.descriptionFr.contains("au-dessus de 60 kg"))
        assertTrue(r.protocolFr.contains("barre"))
    }

    @Test fun shortDistanceRecordKeepsItsRecordedPrecisionAndUnit() {
        val first=run("short-first",today.minusDays(2),0.02)
        val second=run("short-second",today.minusDays(1),0.035)
        val record=RecordsWall.scene(world(listOf(first,second))).records.single()
        assertEquals("0,035",record.valueFr)
        assertEquals("0,02",record.previous.valueFr)
        assertEquals("km",record.unitFr)
        assertEquals(35.0,record.history.last().value,0.0)
    }

    @Test fun unknownTechniqueCannotBecomeARecordOnTheWall() {
        val pairs=listOf(session("a",today.minusDays(2),60.0),session("b",today.minusDays(1),70.0)).map { (session,activity) ->
            val unknown=session.actual.map { it.copy(techniqueOk=null) }
            session.copy(actual=unknown) to activity.copy(sets=unknown)
        }
        val acts=pairs.map {it.second};val sessions=pairs.map {it.first}
        assertTrue(RecordsWall.scene(world(acts,sessions)).records.isEmpty())
        val withheld=JournalNovelties.recordsWall(acts,sessions,emptyList(),zone).rows.filter {it.kind=="STRENGTH"}
        assertEquals(4,withheld.size)
        assertTrue(withheld.all {it.status==RecordStatus.WITHHELD})
    }

    @Test fun distanceAndTestRecordsRespectFamiliesProtocolsAndDirection() {
        val runs = listOf(run("r1", today.minusDays(30), 5.0), run("r2", today.minusDays(20), 4.0), run("r3", today.minusDays(10), 10.5))
        val tests = listOf(
            TestResult("t1", "plank", 60.0, at(today.minusDays(40)), true, true),
            TestResult("t2", "plank", 90.0, at(today.minusDays(30)), true, false), // protocole non respecté : ignoré
            TestResult("t3", "plank", 75.0, at(today.minusDays(20)), true, true),
            TestResult("s1", "sprint", 14.0, at(today.minusDays(40)), true, true, lowerIsBetter = true),
            TestResult("s2", "sprint", 13.2, at(today.minusDays(5)), true, true, lowerIsBetter = true),
        )
        val wall = RecordsWall.scene(world(runs, tests = tests))
        val dist = wall.records.single { it.family == RecordFamily.DISTANCE }
        assertEquals("10,5", dist.valueFr); assertEquals("km", dist.unitFr); assertEquals(listOf(5000.0, 10500.0), dist.history.map { it.value })
        val plank = wall.records.single { it.id == "test-plank" }
        assertEquals(listOf(60.0, 75.0), plank.history.map { it.value })
        val sprint = wall.records.single { it.id == "test-sprint" }
        assertTrue(sprint.lowerIsBetter); assertEquals("13,2", sprint.valueFr)
        assertEquals("le plus récent d'abord", listOf("test-sprint", "dist-RUN", "test-plank"), wall.records.map { it.id })
    }

    @Test fun anEmptyJournalHasNoRecordAndSaysSo() {
        val wall = RecordsWall.scene(world())
        assertTrue(wall.records.isEmpty()); assertTrue(wall.emptyFr!!.contains("aucun record ne s'invente"))
        val single = RecordsWall.scene(world(listOf(run("r", today.minusDays(3), 5.0))))
        assertTrue(single.records.isEmpty()); assertTrue(single.emptyFr!!.contains("référence"))
    }

    // ── Voyage du Corps ──

    @Test fun voyageCoversEveryCalendarPeriodKeepsEmptyOnesAndUsesTheSameEngineWindows() {
        val a = session("a", LocalDate.of(2026, 7, 14), 50.0)
        val b = session("b", LocalDate.of(2026, 9, 2), 55.0)
        val w = world(listOf(a.second, b.second), listOf(a.first, b.first))
        val months = BodyVoyage.periods(w, VoyageUnit.MONTH)
        assertEquals(listOf("M:2026-07", "M:2026-08", "M:2026-09", "M:2026-10"), months.map { it.key })
        assertEquals(listOf(2, 0, 2, 0), months.map { it.sets })
        assertTrue(months[1].empty); assertTrue(months[1].descriptionFr.contains("sans séance enregistrée"))
        assertEquals(LocalDate.of(2026, 8, 1), months[1].window.from); assertEquals(LocalDate.of(2026, 9, 1), months[1].window.until)
        assertEquals("la période en cours s'arrête à aujourd'hui inclus", today.plusDays(1), months.last().window.until)
        val july = DigitalBody.scene(w, BodyLayer.LOAD, months[0].window, false)
        assertTrue(july.highlights.isNotEmpty())
        val august = DigitalBody.scene(w, BodyLayer.LOAD, months[1].window, false)
        assertTrue(august.highlights.isEmpty())
        val share = BodyVoyage.shareFr(months[0], july)!!
        assertTrue(share.contains("estimée") && share.startsWith("Corps numérique · Juillet 2026"))
        assertNull("une période vide ne se partage pas", BodyVoyage.shareFr(months[1], august))
        assertNull("une autre couche ne se partage pas", BodyVoyage.shareFr(months[0], DigitalBody.scene(w, BodyLayer.PAIN, months[0].window, false)))
        assertEquals(listOf("Y:2026"), BodyVoyage.periods(w, VoyageUnit.YEAR).map { it.key })
        assertTrue(BodyVoyage.periods(world(), VoyageUnit.MONTH).isEmpty())
    }

    // ── Demain, repos et orbe-humeur ──

    @Test fun tomorrowAppearsOnlyTheEveningBeforeFromTheRealPlanningWithEquipmentAndGaps() {
        val plan = Plan("tp", "Force", "strength", listOf(Step("a", ex, Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = "")))
        val pain = Pain("p", "épaule", "left", 3, nowAt(8), "rest", emptySet())
        val future = listOf(proposed(today.plusDays(1), "tp"))
        assertNull("avant le soir, rien", Tomorrow.preview(world(future = future, plans = mapOf("tp" to plan), hour = 12)))
        val t = Tomorrow.preview(world(future = future, plans = mapOf("tp" to plan), pains = listOf(pain), hour = 20))!!
        assertEquals("18 h", t.whenFr); assertEquals(1, t.exercisesFr.size)
        assertEquals(AskAction.PreviewPlan("tp"), t.action)
        assertTrue(t.reservesFr.any { it.contains("épaule") }); assertTrue(t.reservesFr.any { it.contains("pas engagée") })
        val unknown = Tomorrow.preview(world(future = listOf(proposed(today.plusDays(1), null, nature = Nature.PLANNED)), hour = 20))!!
        assertTrue(unknown.reservesFr.single().contains("ne détaille pas")); assertEquals(AskAction.OpenPlanning, unknown.action)
        assertTrue(unknown.exercisesFr.isEmpty()); assertTrue(!unknown.equipmentKnown && !unknown.descriptionFr.contains("Sans matériel"))
    }

    @Test fun orbMoodFollowsTheRealPlanningLiveFirstThenDecisionPlannedRestAndQuiet() {
        val empty = MorningBrief.compose(world())
        assertEquals(OrbMood.QUIET, OrbIntents.of(null, empty, false, world()).mood)
        assertEquals(OrbMood.LIVE, OrbIntents.of("1 série sur 9", empty, false, world()).mood)
        // Rien aujourd'hui, une séance dans trois jours : repos, toucher vers le planning.
        val restWorld = world(future = listOf(proposed(today.plusDays(3), null)))
        val rest = OrbIntents.of(null, MorningBrief.compose(restWorld), false, restWorld)
        assertEquals(OrbMood.REST, rest.mood); assertEquals(OrbTap.Open(AskAction.OpenPlanning), rest.tap)
        // Repos la veille au soir d'une séance proposée : le toucher ouvre demain.
        val plan = Plan("tp", "Force", "strength", listOf(Step("a", ex, Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = "")))
        val eve = world(future = listOf(proposed(today.plusDays(1), "tp")), plans = mapOf("tp" to plan), hour = 20)
        val tomorrow = OrbIntents.of(null, MorningBrief.compose(eve), false, eve)
        assertEquals(OrbMood.REST, tomorrow.mood); assertEquals(OrbTap.Open(AskAction.PreviewPlan("tp")), tomorrow.tap)
        assertTrue(tomorrow.detailFr!!.startsWith("Demain 18 h"))
        // Une séance prévue aujourd'hui : braise (proposition), pas repos.
        val planned = world(future = listOf(proposed(today, null, h = 19, nature = Nature.PLANNED)))
        assertEquals(OrbMood.RECOMMENDATION, OrbIntents.of(null, MorningBrief.compose(planned), false, planned).mood)
        assertEquals(OrbMood.GENERATING, OrbIntents.of(null, MorningBrief.compose(restWorld), true, restWorld).mood)
    }

    // ── Ciel du moment ──

    @Test fun skyFollowsLocalHourAndWakesOncePerMoment() {
        assertEquals(SkyMoment.NIGHT, SkyMoment.at(LocalTime.of(4, 59)))
        assertEquals(SkyMoment.DAWN, SkyMoment.at(LocalTime.of(5, 0)))
        assertEquals(SkyMoment.DAY, SkyMoment.at(LocalTime.of(12, 0)))
        assertEquals(SkyMoment.DUSK, SkyMoment.at(LocalTime.of(17, 30)))
        assertEquals(SkyMoment.NIGHT, SkyMoment.at(LocalTime.of(23, 0)))
        assertEquals(30 * 60_000L, SkyMoment.millisUntilNext(LocalTime.of(16, 30)))
        assertEquals(6 * 3_600_000L, SkyMoment.millisUntilNext(LocalTime.of(23, 0)))
    }
}
