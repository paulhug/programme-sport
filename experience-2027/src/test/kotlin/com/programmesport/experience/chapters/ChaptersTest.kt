package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ChaptersTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun at(d: LocalDate, h: Int = 18) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))
    private fun run(id: String, d: LocalDate, km: Double?, min: Long? = 40) = Activity(id, "run", at(d), zone.id, min?.times(60), km?.times(1000), sources = src(at(d)))
    private fun strength(id: String, d: LocalDate, kg: Double): Pair<Session, Activity> {
        val t = at(d)
        val sets = (1..3).map { SetResult("$id-$it", "st", "back_squat", Block.MAIN, it, t + it * 60_000L, Load(LoadKind.BAR_TOTAL, kg), reps = 5) }
        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
        return Session(id, plan, t, null, actual = sets, finished = t + 1_800_000) to Activity(id, "strength", t, zone.id, 1800, sources = src(t), sets = sets)
    }
    private fun world(acts: List<Activity>, sessions: List<Session> = emptyList(), tests: List<TestResult> = emptyList(), goals: List<Goal> = emptyList()) =
        SelfWorld(acts, sessions, goals, tests, now = now, zone = zone)

    @Test fun anEmptyJournalWritesNoChapterAndSaysWhy() {
        val b = Chapters.book(world(emptyList()))
        assertTrue(b.years.isEmpty()); assertTrue(b.memories.isEmpty())
        assertTrue(b.emptyFr!!.contains("première activité enregistrée"))
    }

    @Test fun monthsAndYearsCountOnlyTheJournalAndUnknownDurationsStayUnknown() {
        val acts = listOf(run("a", LocalDate.of(2026, 9, 2), 5.0), run("b", LocalDate.of(2026, 9, 9), 8.0, min = null), run("c", LocalDate.of(2026, 10, 3), 6.0))
        val b = Chapters.book(world(acts))
        assertEquals(listOf(2026), b.years.map { it.year })
        val sep = b.month("m-2026-09")!!
        assertEquals("Septembre 2026", sep.titleFr)
        assertEquals(2, sep.figures.activities)
        assertEquals(2400L, sep.figures.knownSeconds)
        assertEquals(1, sep.figures.unknownDuration)
        assertEquals(13_000.0, sep.figures.distanceM!!, .1)
        val oct = b.month("m-2026-10")!!
        assertEquals("1 activité de moins qu'en septembre", oct.comparedFr)
        // Le plus récent d'abord ; l'année commence au premier mois du journal.
        assertEquals(listOf("m-2026-10", "m-2026-09"), b.years.single().months.map { it.id })
        assertEquals(LocalDate.of(2026, 9, 1), b.years.single().chapter.from)
    }

    @Test fun recordsAreOnlyWhatBeatsEverythingBeforeInTheJournal() {
        val s1 = strength("s1", LocalDate.of(2026, 8, 3), 60.0)
        val s2 = strength("s2", LocalDate.of(2026, 9, 3), 70.0)
        val s3 = strength("s3", LocalDate.of(2026, 10, 3), 65.0)
        val acts = listOf(s1.second, s2.second, s3.second, run("r1", LocalDate.of(2026, 8, 10), 5.0), run("r2", LocalDate.of(2026, 9, 10), 4.0), run("r3", LocalDate.of(2026, 10, 10), 10.0))
        val tests = listOf(TestResult("t1", "pushups", 20.0, at(LocalDate.of(2026, 8, 5)), true, true), TestResult("t2", "pushups", 30.0, at(LocalDate.of(2026, 9, 5)), true, false),
            TestResult("t3", "pushups", 25.0, at(LocalDate.of(2026, 10, 5)), true, true))
        val goal = Goal("g", "Courir 10 km", null, "distance", 10.0, "km", 1.0, null, GoalStatus.COMPLETE, at(LocalDate.of(2026, 1, 1)), at(LocalDate.of(2026, 10, 10)))
        val ms = Chapters.moments(world(acts, listOf(s1.first, s2.first, s3.first), tests, listOf(goal)))
        val loads = ms.filter { it.kind == MomentKind.RECORD_LOAD }
        assertEquals("seule la charge de septembre dépasse tout ce qui précède", 1, loads.size)
        assertEquals(LocalDate.of(2026, 9, 3), loads.single().day)
        assertTrue(loads.single().node is SelfNode.SetRecord)
        assertTrue(loads.single().detailFr.contains("70 kg déclarés") && loads.single().detailFr.contains("60 kg"))
        val dist = ms.filter { it.kind == MomentKind.RECORD_DISTANCE }
        assertEquals(listOf(LocalDate.of(2026, 10, 10)), dist.map { it.day })
        // Le test de septembre n'a pas respecté le protocole : il ne compte pas ; 25 bat 20.
        val test = ms.filter { it.kind == MomentKind.RECORD_TEST }
        assertEquals(listOf("test-t3"), test.map { it.id })
        assertTrue(ms.any { it.kind == MomentKind.GOAL && it.detailFr.startsWith("Marqué atteint") })
        assertEquals(1, ms.count { it.kind == MomentKind.BEGINNING })
        assertEquals(1, ms.count { it.kind == MomentKind.FIRST })
    }

    @Test fun streaksPausesAndReturnsAreCalendarFacts() {
        val start = LocalDate.of(2026, 6, 1) // un lundi
        val streak = (0 until 5).flatMap { wk -> listOf(run("w$wk-a", start.plusWeeks(wk.toLong()), 5.0), run("w$wk-b", start.plusWeeks(wk.toLong()).plusDays(2), 5.0)) }
        val back = run("back", LocalDate.of(2026, 8, 20), 5.0)
        val w = world(streak + back)
        val ps = Chapters.periods(w)
        val s = ps.single { it.kind == PeriodKind.STREAK }
        assertEquals("5 semaines d'affilée", s.titleFr)
        val p = ps.single { it.kind == PeriodKind.PAUSE }
        assertEquals(LocalDate.of(2026, 8, 20), p.until)
        val ret = Chapters.moments(w).single { it.kind == MomentKind.RETURN }
        assertEquals(LocalDate.of(2026, 8, 20), ret.day)
        val book = Chapters.book(w)
        assertEquals("Régularité", book.month("m-2026-06")!!.kickerFr)
        assertEquals("Reprise", book.month("m-2026-08")!!.kickerFr)
        assertNotNull(book.month("m-2026-09")!!.emptyFr)
    }

    @Test fun memoriesComeFromTheSameDateAndSayHowNear() {
        val w = world(listOf(run("y1", today.minusYears(1).plusDays(2), 7.0), run("m1", today.minusMonths(1), 3.0), run("old", today.minusYears(1).minusDays(20), 9.0)))
        val mem = Chapters.memories(w)
        assertEquals(listOf("Il y a un mois", "Il y a un an (à 2 jours près)"), mem.map { it.offsetFr })
        assertEquals(SelfNode.Activity("y1"), mem[1].node)
        assertTrue(Chapters.memories(world(listOf(run("x", today.minusDays(40), 3.0)))).isEmpty())
    }

    @Test fun theGlanceShowsLiveProgressOrTheNextIntentionAndNeverHealth() {
        val s = strength("live", today, 50.0).first.copy(finished = null, current = "st")
        val g = Glance.snapshot(world(listOf(run("a", today, 5.0))), s)
        assertEquals("3 séries sur 3", g.live!!.progressFr)
        assertEquals("1 activité cette semaine", g.weekFr)
        assertTrue(g.descriptionFr.startsWith("Séance en cours"))
        assertEquals(Glance.PRIVACY_FR, g.privacyFr)
        val idle = Glance.snapshot(world(emptyList()), null)
        assertNull(idle.live); assertNull(idle.next)
        assertTrue(idle.descriptionFr.contains("Aucune séance prévue"))
        assertEquals("Octobre 2026 · page encore blanche", idle.chapterFr)
    }

    @Test fun aSharedChapterNeverCarriesTheBodyOrPrivateFacts() {
        val c = Chapters.book(world(listOf(run("a", LocalDate.of(2026, 10, 3), 6.0)))).month("m-2026-10")!!.copy(body = listOf("Cuisses" to "4 séries"),
            storyFr = "1 activité, cuisses en tête de la sollicitation estimée, douleur, santé, note.", moments =
                (1..5).map { i -> Moment("moment-$i", MomentKind.RECORD_LOAD, today.minusDays(i.toLong()), "Charge $i", "$i kg", "Journal", null) } +
                    Moment("first", MomentKind.FIRST, today, "Première fois", "Détail privé", "Journal", null))
        val text = Chapters.shareFr(c)
        assertTrue(text.startsWith("Octobre 2026"))
        assertFalse(text.contains("sollicitation", ignoreCase = true)); assertFalse(text.contains("Cuisses"))
        assertFalse(text.contains("douleur", ignoreCase = true)); assertFalse(text.contains("santé", ignoreCase = true))
        assertFalse(text.contains("note", ignoreCase = true))
        assertEquals(4, text.lines().count { it.startsWith("• ") })
        assertFalse(text.contains("Première fois"))
        assertFalse(text.contains("Détail privé"))
        assertTrue(text.endsWith("Composé par Programme Sport depuis mon journal."))
    }
}
