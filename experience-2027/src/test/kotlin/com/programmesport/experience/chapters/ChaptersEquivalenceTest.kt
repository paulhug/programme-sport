package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.copilot.SelfWorld
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P10 C-18 — Équivalence structurelle avec l'oracle d'origine. L'optimisation des chapitres (préparation unique,
 * découpe bornée, mondes réduits pour le corps) doit produire **exactement** le même livre que l'algorithme d'avant
 * ([ReferenceChapters], copie fidèle du code du commit 21e629f) : mêmes chiffres, mêmes moments, mêmes périodes,
 * mêmes souvenirs, mêmes corps estimés, mêmes textes — bit à bit, sur des mondes variés et déterministes.
 *
 * Toute divergence ici est une régression silencieuse : le mandat P10 interdit de perdre, inventer ou requalifier
 * un fait au nom de la réactivité.
 */
class ChaptersEquivalenceTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ts(d: LocalDate, h: Int = 18, m: Int = 0, s: Int = 0, nanos: Int = 0, z: ZoneId = zone) =
        d.atTime(h, m, s, nanos).atZone(z).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))
    private fun run(id: String, d: LocalDate, km: Double?, min: Long? = 40, z: ZoneId = zone) =
        Activity(id, "run", ts(d, z = z), z.id, min?.times(60), km?.times(1000), sources = src(ts(d, z = z)))

    private fun strength(id: String, d: LocalDate, kg: Double, exercise: String = "back_squat", h: Int = 18): Pair<Session, Activity> {
        val t = ts(d, h)
        val sets = (1..3).map { SetResult("$id-$it", "st", exercise, Block.MAIN, it, t + it * 60_000L, Load(LoadKind.BAR_TOTAL, kg), reps = 5) }
        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", exercise, Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
        return Session(id, plan, t, null, actual = sets, finished = t + 1_800_000) to Activity(id, "strength", t, zone.id, 1800, sources = src(t), sets = sets)
    }

    /** Compare tout ce qui se lit d'un monde : le livre entier, plus chaque chapitre partagé et chaque relief hebdo. */
    private fun assertSameBook(label: String, w: SelfWorld) {
        val expected = ReferenceChapters.book(w)
        val actual = Chapters.book(w)
        assertEquals("book complet — $label", expected, actual)
        val chapters = actual.years.flatMap { it.months } + actual.years.map { it.chapter }
        for (c in chapters) {
            assertEquals("shareFr ${c.id} — $label", ReferenceChapters.shareFr(c), Chapters.shareFr(c))
            assertEquals("weeks ${c.id} — $label", ReferenceChapters.weeks(w, c), Chapters.weeks(w, c))
        }
    }

    // ── Petits mondes aux limites ────────────────────────────────────────────────────────────────────────────────

    @Test fun emptyAndSingletonWorldsStayIdentical() {
        assertSameBook("vide", SelfWorld(emptyList(), now = now, zone = zone))
        assertSameBook("une activité", SelfWorld(listOf(run("a", today, 5.0)), now = now, zone = zone))
        assertSameBook("une activité hier", SelfWorld(listOf(run("a", today.minusDays(1), 5.0)), now = now, zone = zone))
        assertSameBook("durée inconnue seulement", SelfWorld(listOf(run("a", today.minusDays(3), 5.0, min = null)), now = now, zone = zone))
        assertSameBook("distance absente", SelfWorld(listOf(run("a", today.minusDays(3), null)), now = now, zone = zone))
    }

    @Test fun boundariesMonthYearDstAndLeapStayIdentical() {
        val todayD = LocalDate.of(2027, 1, 2)
        val nowD = todayD.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        fun runAt(id: String, t: Long, km: Double = 5.0) = Activity(id, "run", t, zone.id, 1800, km * 1000, sources = src(t))
        val acts = listOf(
            runAt("mar-28-2359", ts(LocalDate.of(2026, 3, 28), 23, 59)),
            runAt("dst-spring-0030", ts(LocalDate.of(2026, 3, 29), 0, 30)),
            runAt("dst-spring-2345", ts(LocalDate.of(2026, 3, 29), 23, 45)),
            runAt("dst-fall-0030", ts(LocalDate.of(2026, 10, 25), 0, 30)),
            runAt("dst-fall-0130", ts(LocalDate.of(2026, 10, 25), 1, 30)),
            runAt("sep-30-235959", ts(LocalDate.of(2026, 9, 30), 23, 59, 59)),
            runAt("sep-30-last-ms", ts(LocalDate.of(2026, 9, 30), 23, 59, 59, 999_999_999)),
            runAt("oct-01-first-ms", ts(LocalDate.of(2026, 10, 1), 0, 0, 0, 0)),
            runAt("dec-31-2359", ts(LocalDate.of(2026, 12, 31), 23, 59)),
            runAt("jan-01-0000", ts(LocalDate.of(2027, 1, 1), 0, 0)),
            runAt("leap", ts(LocalDate.of(2024, 2, 29), 10, 0)),
        )
        // Séance close à cheval sur minuit et changement de mois : début le 30 septembre 23:57,
        // une série le 30 à 23:58, une le 1er octobre à 00:01.
        val crossT = ts(LocalDate.of(2026, 9, 30), 23, 57)
        val crossSets = listOf(
            SetResult("cross-s1", "st", "back_squat", Block.MAIN, 1, crossT + 60_000L, Load(LoadKind.BAR_TOTAL, 60.0), reps = 5),
            SetResult("cross-s2", "st", "back_squat", Block.MAIN, 2, crossT + 240_000L, Load(LoadKind.BAR_TOTAL, 60.0), reps = 5),
        )
        val cross = Session("cross", Plan("p-cross", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 2, 5, rest = 120, instruction = "", purpose = ""))),
            crossT, null, actual = crossSets, finished = crossT + 780_000L)
        val crossAct = Activity("cross", "strength", crossT, zone.id, 780, sources = src(crossT), sets = crossSets)
        val w = SelfWorld(acts + crossAct, listOf(cross), emptyList(), emptyList(),
            anatomy = AnatomyV2.default.exercises, now = nowD, zone = zone)
        assertSameBook("bords de mois/année/DST/29 février + séance à cheval", w)
    }

    @Test fun duplicatesAndSameInstantSessionsKeepTheJournalOrder() {
        val d = LocalDate.of(2026, 9, 15)
        val sZ = strength("zz", d, 60.0)
        val sA = strength("aa", d, 65.0)
        val acts = listOf(run("dup-a", d, 5.0), run("dup-b", d, 6.0), sZ.second, sA.second)
        assertSameBook("doublons + égalité d'instant", SelfWorld(acts, listOf(sA.first, sZ.first), now = now, zone = zone))
    }

    @Test fun farTimezonesAndMidnightInstantsStayIdentical() {
        val kiri = ZoneId.of("Pacific/Kiritimati")   // UTC+14 : la journée locale devance l'instant
        val anchor = ZoneId.of("America/Anchorage")  // UTC-9
        for (z in listOf(kiri, anchor)) {
            val acts = listOf(
                run("k1", LocalDate.of(2024, 1, 1), 5.0, z = z),
                run("k2", LocalDate.of(2025, 6, 15), 6.0, z = z),
                run("k3", LocalDate.of(2025, 12, 31), 7.0, z = z),
                run("k4", LocalDate.of(2026, 1, 1), 7.5, z = z),
                run("k5", LocalDate.of(2026, 10, 26), 8.0, min = null, z = z),
            )
            val nowK = LocalDate.of(2026, 10, 27).atTime(12, 0).atZone(z).toInstant().toEpochMilli()
            assertSameBook("fuseau ${z.id}", SelfWorld(acts, now = nowK, zone = z))
        }
    }

    // ── Le journal de cinq ans, avec et sans catalogue anatomique ────────────────────────────────────────────────

    /** Même générateur déterministe que ChaptersLongJournalTest, condensé : cinq ans, pause d'un été, durées inconnues. */
    private fun fiveYears(): SelfWorld {
        val rnd = Random(20271030L)
        val acts = mutableListOf<Activity>()
        val sessions = mutableListOf<Session>()
        val tests = mutableListOf<TestResult>()
        val first = LocalDate.of(2022, 3, 1)
        val last = LocalDate.of(2026, 10, 26)
        var n = 0
        fun nid(p: String) = "$p-${n++}"
        var squat = 42.5
        var stamped = YearMonth.of(2022, 2)
        fun inPause(d: LocalDate) = !d.isBefore(LocalDate.of(2023, 7, 31)) && !d.isAfter(LocalDate.of(2023, 9, 1))
        var day = first
        while (!day.isAfter(last)) {
            val week = day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            val years = day.year - first.year
            if (!inPause(day)) {
                when (day.dayOfWeek) {
                    DayOfWeek.MONDAY -> {
                        val ym = YearMonth.from(day)
                        if (ym != stamped) { stamped = ym; squat += 2.5 }
                        val sid = nid("se"); val t = ts(day, 18)
                        val sets = (1..3).map { SetResult("$sid-$it", "st", "back_squat", Block.MAIN, it, t + it * 90_000L, Load(LoadKind.BAR_TOTAL, squat), reps = 5) }
                        val plan = Plan("p-$sid", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
                        sessions += Session(sid, plan, t, null, actual = sets, finished = t + 1_500_000L)
                        acts += Activity(sid, "strength", t, zone.id, 1500, sources = src(t), sets = sets)
                        acts += Activity(nid("walk"), "walk", ts(day, 20, 30), zone.id, 2400, 3500.0, sources = src(ts(day, 20, 30)))
                    }
                    DayOfWeek.TUESDAY -> {
                        acts += Activity(nid("run"), "run", ts(day, 7, 30), zone.id, 2100, 4200.0, sources = src(ts(day, 7, 30)))
                        if (rnd.nextInt(2) == 0) acts += Activity(nid("run"), "run", ts(day, 19), zone.id, null, 3000.0, sources = src(ts(day, 19)))
                    }
                    DayOfWeek.WEDNESDAY ->
                        if (week % 2 == 0) acts += Activity(nid("bike"), "bike", ts(day, 8), zone.id, 4500, 18000.0, sources = src(ts(day, 8)))
                        else acts += Activity(nid("walk"), "walk", ts(day, 9), zone.id, 2700, 4200.0, sources = src(ts(day, 9)))
                    DayOfWeek.THURSDAY -> {} // jour de repos dans cette variante condensée
                    DayOfWeek.FRIDAY -> {
                        acts += Activity(nid("run"), "run", ts(day, 18), zone.id, 2100, 5200.0, sources = src(ts(day, 18)))
                        if (week % 2 == 1) acts += Activity(nid("run"), "run", ts(day, 21, 30), zone.id, 0, 2600.0, sources = src(ts(day, 21, 30)))
                    }
                    DayOfWeek.SATURDAY -> acts += Activity(nid("run"), "run", ts(day, 9, 30), zone.id, 2400, 8000.0, sources = src(ts(day, 9, 30)))
                    DayOfWeek.SUNDAY -> if (week % 3 == 0) acts += Activity(nid("swim"), "swim", ts(day, 10), zone.id, 1800, 1200.0, sources = src(ts(day, 10)))
                }
                if (day.dayOfMonth == 2) tests += TestResult("t-${YearMonth.from(day)}", "pushups", 20 + rnd.nextInt(10).toDouble(), ts(day, 8), true, true)
            }
            day = day.plusDays(1)
        }
        val base = SelfWorld(acts.toList(), sessions.toList(), emptyList(), tests.toList(), now = now, zone = zone)
        return base.copy(anatomy = AnatomyV2.default.exercises)
    }

    @Test fun fiveYearsWithAnatomyProduceTheIdenticalBook() {
        assertSameBook("cinq ans avec catalogue anatomique", fiveYears())
    }

    @Test fun fiveYearsWithoutAnatomyProduceTheIdenticalBook() {
        assertSameBook("cinq ans sans catalogue (corps indisponible)", fiveYears().copy(anatomy = null))
    }

    // ── Surcharges publiques avec des faits non triés (le repli de memories/pick) ───────────────────────────────

    @Test fun publicOverloadsWithUnsortedFactsStayIdentical() {
        val w = fiveYears()
        val unsorted = w.activities.filter { ActivityFacts.isObserved(it) }.shuffled(Random(42))
        assertEquals("periods(faits non triés)", ReferenceChapters.periods(w, unsorted), Chapters.periods(w, unsorted))
        assertEquals("moments(faits non triés)", ReferenceChapters.moments(w, unsorted), Chapters.moments(w, unsorted))
        assertEquals("memories(faits non triés)", ReferenceChapters.memories(w, unsorted), Chapters.memories(w, unsorted))
        // Et triés : identique aussi.
        val sorted = unsorted.sortedBy { it.at }
        assertEquals("periods(faits triés)", ReferenceChapters.periods(w, sorted), Chapters.periods(w, sorted))
        assertEquals("moments(faits triés)", ReferenceChapters.moments(w, sorted), Chapters.moments(w, sorted))
        assertEquals("memories(faits triés)", ReferenceChapters.memories(w, sorted), Chapters.memories(w, sorted))
    }

    // ── Mondes aléatoires déterministes : la propriété tient au-delà des fixtures ───────────────────────────────

    @Test fun randomizedWorldsStayIdentical() {
        val sports = listOf("run", "walk", "bike", "swim", "strength", "hike")
        for (seed in longArrayOf(1, 7, 202, 2027, 90210)) {
            val rnd = Random(seed)
            val acts = mutableListOf<Activity>()
            val sessions = mutableListOf<Session>()
            var day = LocalDate.of(2024, 1, 1).plusDays(rnd.nextInt(300).toLong())
            val span = 400 + rnd.nextInt(500)
            repeat(span) {
                day = day.plusDays(rnd.nextInt(3).toLong())
                repeat(rnd.nextInt(3)) {
                    val sport = sports[rnd.nextInt(sports.size)]
                    val t = ts(day, rnd.nextInt(22), rnd.nextInt(59))
                    val dur = listOf(1800L, 2400L, null, 0L)[rnd.nextInt(4)]
                    val km = if (rnd.nextInt(3) == 0) null else 2.0 + rnd.nextInt(90) / 2.0
                    val id = "a-$seed-${acts.size}"
                    val sets = if (sport == "strength") (1..1 + rnd.nextInt(3)).map {
                        SetResult("$id-s$it", "st", "back_squat", Block.MAIN, it, t + it * 90_000L, Load(LoadKind.BAR_TOTAL, 40.0 + rnd.nextInt(40)), reps = 5)
                    } else emptyList()
                    if (sets.isNotEmpty()) {
                        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
                        sessions += Session(id, plan, t, null, actual = sets, finished = t + 900_000L)
                    }
                    acts += Activity(id, sport, t, zone.id, dur, km?.times(1000), sources = src(t), sets = sets)
                }
            }
            val w = SelfWorld(acts.toList(), sessions.toList(), now = ts(day.plusDays(2), 12), zone = zone,
                anatomy = if (seed % 2 == 0L) AnatomyV2.default.exercises else null)
            assertSameBook("monde aléatoire graine $seed (${acts.size} activités)", w)
        }
    }
}
