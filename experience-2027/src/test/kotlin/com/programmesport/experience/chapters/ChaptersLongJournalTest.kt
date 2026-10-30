package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.BodyLayer
import com.programmesport.experience.body.BodySpan
import com.programmesport.experience.body.BodyWindow
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Lane
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.util.Random
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

/**
 * P10 C-18 — Chapitres sur cinq ans. Journal synthétique déterministe (aucune donnée personnelle) : environ
 * 2 000 activités, plus de 300 séances guidées closes et leurs séries, des tests, des objectifs, plusieurs sports,
 * des mois vides, une longue pause, des doublons non qualifiés et des instants aux limites (minuit, bords de mois
 * et d'année, heures d'été/hiver). Chaque chiffre du livre est recalculé indépendamment depuis les données brutes :
 * rien ne doit être perdu, inventé, requalifié ou fuiter d'une lecture à l'autre.
 */
class ChaptersLongJournalTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ts(d: LocalDate, h: Int = 18, m: Int = 0, s: Int = 0, nanos: Int = 0) =
        d.atTime(h, m, s, nanos).atZone(zone).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))
    private fun run(id: String, d: LocalDate, km: Double?, min: Long? = 40) = Activity(id, "run", ts(d), zone.id, min?.times(60), km?.times(1000), sources = src(ts(d)))

    private fun strength(id: String, d: LocalDate, kg: Double, exercise: String = "back_squat"): Pair<Session, Activity> {
        val t = ts(d)
        val sets = (1..3).map { SetResult("$id-$it", "st", exercise, Block.MAIN, it, t + it * 60_000L, Load(LoadKind.BAR_TOTAL, kg), reps = 5) }
        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", exercise, Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
        return Session(id, plan, t, null, actual = sets, finished = t + 1_800_000) to Activity(id, "strength", t, zone.id, 1800, sources = src(t), sets = sets)
    }

    private fun bodyweight(id: String, d: LocalDate): Pair<Session, Activity> {
        val t = ts(d)
        val sets = (1..3).map { SetResult("$id-$it", "st", "pull_up", Block.MAIN, it, t + it * 60_000L, Load(LoadKind.BODYWEIGHT, null), reps = 8) }
        val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", "pull_up", Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = "")))
        return Session(id, plan, t, null, actual = sets, finished = t + 1_200_000) to Activity(id, "strength", t, zone.id, 1200, sources = src(t), sets = sets)
    }

    private fun world(acts: List<Activity>, sessions: List<Session> = emptyList(), tests: List<TestResult> = emptyList(),
                      goals: List<Goal> = emptyList(), anatomyOn: Boolean = false, nowMs: Long = now) =
        SelfWorld(acts, sessions, goals, tests, anatomy = if (anatomyOn) AnatomyV2.default.exercises else null, now = nowMs, zone = zone)

    // ── Le journal de cinq ans, déterministe ─────────────────────────────────────────────────────────────────────

    private class Journal5(val activities: List<Activity>, val sessions: List<Session>, val tests: List<TestResult>, val goals: List<Goal>)

    /**
     * Cinq ans (mars 2022 → octobre 2026), tout synthétique et reproductible : graine fixe, semaine type stable
     * (lundi force + marche, mardi course, mercredi vélo/marche, jeudi force une semaine sur deux, vendredi course,
     * samedi course/marche, dimanche nage une semaine sur trois), une pause d'un été entier (rien du 31 juillet au
     * 1er septembre 2023 inclus : août reste vide, reprise le samedi 2 septembre), des durées inconnues (mardi soir)
     * et des durées nulles (vendredi soir : zéro n'est pas une mesure), des instants aux bords de mois, d'année,
     * d'heure d'été/hiver et un 29 février.
     */
    private fun fiveYearJournal(): Journal5 {
        val rnd = Random(20271030L)
        val acts = mutableListOf<Activity>()
        val sessions = mutableListOf<Session>()
        val tests = mutableListOf<TestResult>()
        val goals = mutableListOf<Goal>()
        val first = LocalDate.of(2022, 3, 1)
        val last = LocalDate.of(2026, 10, 26)
        fun inPause(d: LocalDate) = !d.isBefore(LocalDate.of(2023, 7, 31)) && !d.isAfter(LocalDate.of(2023, 9, 1))
        var n = 0
        fun nid(p: String) = "$p-${n++}"
        var squat = 42.5
        var front = 30.0
        var stamped = YearMonth.of(2022, 2)
        var testIndex = 0

        fun addStrength(d: LocalDate, sqKg: Double, fsKg: Double?) {
            val sid = nid("se")
            val t = ts(d, 18)
            val sets = mutableListOf<SetResult>()
            var ordinal = 0
            (1..3).forEach { sets += SetResult("$sid-sq$it", "st", "back_squat", Block.MAIN, ++ordinal, t + ordinal * 90_000L, Load(LoadKind.BAR_TOTAL, sqKg), reps = 5) }
            if (fsKg != null) (1..3).forEach { sets += SetResult("$sid-fs$it", "st2", "front_squat", Block.MAIN, ++ordinal, t + ordinal * 90_000L, Load(LoadKind.BAR_TOTAL, fsKg), reps = 5) }
            val plan = Plan("p-$sid", "Force", "strength", listOf(
                Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = ""),
                Step("st2", "front_squat", Block.MAIN, 3, 5, rest = 90, instruction = "", purpose = "")))
            sessions += Session(sid, plan, t, null, actual = sets.toList(), finished = t + 1_500_000L)
            acts += Activity(sid, "strength", t, zone.id, 1500, sources = src(t), sets = sets.toList())
        }
        fun addEndurance(id: String, d: LocalDate, sport: String, h: Int, m: Int, km: Double, durationSec: Long?) {
            val t = ts(d, h, m)
            acts += Activity(id, sport, t, zone.id, durationSec, km * 1000, sources = src(t))
        }

        var day = first
        while (!day.isAfter(last)) {
            val week = day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            val years = day.year - first.year
            if (!inPause(day)) {
                when (day.dayOfWeek) {
                    DayOfWeek.MONDAY -> {
                        // Première séance du mois : meilleur strict ; mars 2024 : égalité, donc jamais un record.
                        val ym = YearMonth.from(day)
                        if (ym != stamped) {
                            stamped = ym
                            if (ym != YearMonth.of(2024, 3)) { squat += 2.5; front += 1.25 }
                        }
                        addStrength(day, squat, front)
                        addEndurance(nid("walk"), day, "walk", 20, 30, 3.0 + rnd.nextDouble() * 1.5, 2400)
                    }
                    DayOfWeek.TUESDAY -> {
                        addEndurance(nid("run"), day, "run", 7, 30, 4.0 + years * 0.8 + rnd.nextDouble() * 1.5, 2100)
                        if (rnd.nextInt(2) == 0) addEndurance(nid("run"), day, "run", 19, 0, 3.0 + rnd.nextDouble(), null) // durée inconnue
                    }
                    DayOfWeek.WEDNESDAY ->
                        if (week % 2 == 0) addEndurance(nid("bike"), day, "bike", 8, 0, 15.0 + rnd.nextDouble() * 8, 4500)
                        else addEndurance(nid("walk"), day, "walk", 9, 0, 3.0 + rnd.nextDouble() * 2, 2700)
                    DayOfWeek.THURSDAY ->
                        if (week % 2 == 0) addStrength(day, squat * (0.72 + rnd.nextDouble() * 0.10), null)
                    DayOfWeek.FRIDAY -> {
                        addEndurance(nid("run"), day, "run", 18, 0, 4.5 + years * 0.8 + rnd.nextDouble() * 2, 2100)
                        if (week % 2 == 1) addEndurance(nid("run"), day, "run", 21, 30, 2.5 + rnd.nextDouble(), 0) // zéro n'est pas une mesure
                    }
                    DayOfWeek.SATURDAY -> {
                        addEndurance(nid("run"), day, "run", 9, 30, 5.0 + years * 1.0 + rnd.nextDouble() * 2.5, 2400)
                        if (week % 2 == 0) addEndurance(nid("walk"), day, "walk", 16, 0, 4.0 + rnd.nextDouble() * 2, 3000)
                    }
                    DayOfWeek.SUNDAY ->
                        if (week % 3 == 0) addEndurance(nid("swim"), day, "swim", 10, 0, 1.0 + rnd.nextDouble(), 1800)
                }
                if (day.dayOfMonth == 2) {
                    val ym = YearMonth.from(day)
                    // Pompes : +1 tous les trois mois (les égalités intermédiaires ne sont pas des records) ;
                    // une tentative sur treize ne respecte pas le protocole et n'entre jamais dans la chaîne.
                    tests += TestResult("t-push-$ym", "pushups", (20 + testIndex / 3).toDouble(), ts(day, 8, 0), true, testIndex % 13 != 5)
                    if (testIndex % 2 == 0) tests += TestResult("t-plank-$ym", "plank", (60 + testIndex / 3 * 5).toDouble(), ts(day, 8, 30), true, true)
                    if (testIndex % 6 == 3) tests += TestResult("t-sprint-$ym", "sprint_30m", 4.8 - testIndex * 0.02, ts(day, 9, 0), true, true, lowerIsBetter = true)
                    testIndex++
                }
            }
            day = day.plusDays(1)
        }
        // Instants aux limites : dernières/ premières millisecondes de mois, bords d'année, heures d'été/hiver, 29 février.
        addEndurance("edge-mar-28-2359", LocalDate.of(2026, 3, 28), "run", 23, 59, 5.0, 1800)
        addEndurance("edge-dst-spring", LocalDate.of(2026, 3, 29), "run", 0, 30, 4.0, 1500)   // dimanche, passage à l'heure d'été
        addEndurance("edge-dst-fall", LocalDate.of(2026, 10, 25), "run", 1, 30, 4.0, 1500)    // dimanche, retour à l'heure d'hiver
        acts += Activity("edge-sep-ms", "run", ts(LocalDate.of(2026, 9, 30), 23, 59, 59, 999_999_999), zone.id, 1800, 5000.0,
            sources = src(ts(LocalDate.of(2026, 9, 30), 23, 59, 59)))
        acts += Activity("edge-oct-ms", "run", ts(LocalDate.of(2026, 10, 1), 0, 0, 0, 0), zone.id, 1800, 5000.0, sources = src(ts(LocalDate.of(2026, 10, 1))))
        addEndurance("edge-dec-31", LocalDate.of(2025, 12, 31), "run", 23, 59, 6.0, 1800)
        addEndurance("edge-jan-01", LocalDate.of(2026, 1, 1), "run", 0, 0, 6.5, 1800)
        addEndurance("edge-leap", LocalDate.of(2024, 2, 29), "run", 12, 0, 7.0, 2100)
        // Doublons non qualifiés : deux entrées distinctes à la même seconde, jamais fusionnées.
        acts += run("dup-1", LocalDate.of(2026, 5, 5), 5.0)
        acts += run("dup-2", LocalDate.of(2026, 5, 5), 5.0)
        // Objectifs : cinq atteints (datés du changement de statut), deux actifs (aucun moment).
        listOf(
            Goal("g1", "Courir 10 km", null, "distance", 10.0, "km", 1.0, null, GoalStatus.COMPLETE, ts(LocalDate.of(2022, 3, 1)), ts(LocalDate.of(2022, 12, 31))),
            Goal("g2", "Squatter 100 kg", null, "load", 100.0, "kg", 1.0, null, GoalStatus.COMPLETE, ts(LocalDate.of(2023, 1, 2)), ts(LocalDate.of(2023, 6, 30))),
            Goal("g3", "Nager 2 km", null, "distance", 2.0, "km", 1.0, null, GoalStatus.COMPLETE, ts(LocalDate.of(2024, 1, 1)), ts(LocalDate.of(2024, 6, 30))),
            Goal("g4", "Vélo 25 km", null, "distance", 25.0, "km", 1.0, null, GoalStatus.COMPLETE, ts(LocalDate.of(2025, 1, 5)), ts(LocalDate.of(2025, 6, 30))),
            Goal("g5", "Reprendre après l'été", null, "count", 4.0, "séances", 1.0, null, GoalStatus.COMPLETE, ts(LocalDate.of(2023, 9, 2)), ts(LocalDate.of(2023, 9, 30))),
            Goal("g6", "Courir un semi", null, "distance", 21.1, "km", 1.0, null, GoalStatus.ACTIVE, ts(LocalDate.of(2026, 1, 1)), ts(LocalDate.of(2026, 1, 1))),
            Goal("g7", "Front squat 80 kg", null, "load", 80.0, "kg", 1.0, null, GoalStatus.ACTIVE, ts(LocalDate.of(2026, 2, 1)), ts(LocalDate.of(2026, 2, 1))),
        ).forEach { goals += it }
        return Journal5(acts.toList(), sessions.toList(), tests.toList(), goals.toList())
    }

    private fun fiveYearWorld(j: Journal5) = SelfWorld(j.activities, j.sessions, j.goals, j.tests, anatomy = AnatomyV2.default.exercises, now = now, zone = zone)

    private fun dayOf(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    /** Recalcul indépendant des chiffres d'une période, depuis les données brutes (le témoin avant/après). */
    private class Oracle(val activities: Int, val activeDays: Int, val knownSeconds: Long?, val unknown: Int, val distanceM: Double?,
                         val lanes: List<LaneCount>, val closed: Int, val signatures: List<String>)

    private fun oracle(facts: List<Activity>, sessions: List<Session>, from: LocalDate, until: LocalDate): Oracle {
        val inside = facts.filter { val d = dayOf(it.at); !d.isBefore(from) && d.isBefore(until) }
        val secs = inside.mapNotNull { (it.activeDuration ?: it.duration)?.takeIf { s -> s > 0 } }
        val dist = inside.mapNotNull { it.distanceM?.takeIf { d -> d > 0 } }
        val closed = sessions.filter { s -> s.finished != null && !dayOf(s.started).isBefore(from) && dayOf(s.started).isBefore(until) }.sortedBy { it.started }
        return Oracle(inside.size, inside.map { dayOf(it.at) }.distinct().size, secs.takeIf { it.isNotEmpty() }?.sum(),
            inside.size - secs.size, dist.takeIf { it.isNotEmpty() }?.sum(),
            inside.groupingBy { Lane.of(it.sport) }.eachCount().map { LaneCount(it.key, it.value) }.sortedByDescending { it.count },
            closed.size, closed.map { it.id })
    }

    // ── Cinq ans : rien de perdu, rien d'inventé ─────────────────────────────────────────────────────────────────

    @Test fun fiveYearsOfJournalKeepEveryFactInItsExactPeriod() {
        val j = fiveYearJournal()
        val w = fiveYearWorld(j)
        val facts = j.activities.filter { ActivityFacts.isObserved(it) }.sortedBy { it.at }
        assertTrue("journal volumineux : ${facts.size} activités", facts.size >= 1800)
        assertTrue("300 séances closes ou plus : ${j.sessions.count { it.finished != null }}", j.sessions.count { it.finished != null } >= 300)
        assertTrue("séries nombreuses : ${j.sessions.sumOf { it.actual.size }}", j.sessions.sumOf { it.actual.size } >= 1500)
        val b = Chapters.book(w)
        assertEquals(listOf(2026, 2025, 2024, 2023, 2022), b.years.map { it.year })
        val chrono = b.years.asReversed().flatMap { it.months.asReversed() }
        val expectedMonths = generateSequence(YearMonth.of(2022, 3)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.of(2026, 10)) }.toList()
        assertEquals(56, expectedMonths.size)
        assertEquals("56 mois sans trou, du premier à aujourd'hui", expectedMonths.map { "m-$it" }, chrono.map { it.id })
        val firstDay = (facts.map { dayOf(it.at) } + j.tests.map { dayOf(it.at) }).min()
        for (m in expectedMonths) {
            val c = b.month("m-$m")!!
            val o = oracle(facts, j.sessions, m.atDay(1), m.plusMonths(1).atDay(1))
            assertEquals("activités $m", o.activities, c.figures.activities)
            assertEquals("jours actifs $m", o.activeDays, c.figures.activeDays)
            assertEquals("durée connue $m", o.knownSeconds, c.figures.knownSeconds)
            assertEquals("durées inconnues $m", o.unknown, c.figures.unknownDuration)
            if (o.distanceM == null) assertNull("distance $m", c.figures.distanceM) else assertEquals("distance $m", o.distanceM, c.figures.distanceM!!, 1e-6)
            assertEquals("couloirs $m", o.lanes, c.figures.lanes)
            assertEquals("séances closes $m", o.closed, c.figures.sessionsClosed)
            assertEquals("signatures $m", o.signatures, c.signatures)
        }
        for (shelf in b.years) {
            val from = maxOf(LocalDate.of(shelf.year, 1, 1), firstDay.withDayOfMonth(1))
            val o = oracle(facts, j.sessions, from, LocalDate.of(shelf.year + 1, 1, 1))
            val c = shelf.chapter
            assertEquals("activités ${shelf.year}", o.activities, c.figures.activities)
            assertEquals("jours actifs ${shelf.year}", o.activeDays, c.figures.activeDays)
            assertEquals("durée connue ${shelf.year}", o.knownSeconds, c.figures.knownSeconds)
            assertEquals("durées inconnues ${shelf.year}", o.unknown, c.figures.unknownDuration)
            if (o.distanceM == null) assertNull("distance ${shelf.year}", c.figures.distanceM) else assertEquals("distance ${shelf.year}", o.distanceM, c.figures.distanceM!!, 1e-6)
            assertEquals("couloirs ${shelf.year}", o.lanes, c.figures.lanes)
            assertEquals("séances closes ${shelf.year}", o.closed, c.figures.sessionsClosed)
            assertEquals("signatures ${shelf.year}", o.signatures, c.signatures)
        }
        // Conservation : chaque fait compte exactement une fois, dans son mois et dans son année.
        assertEquals(facts.size, chrono.sumOf { it.figures.activities })
        assertEquals(facts.size, b.years.sumOf { it.chapter.figures.activities })
        // Le mois vide de l'été 2023 reste une page, dite vide ; la reprise tombe le jour du retour.
        val august = b.month("m-2023-08")!!
        assertEquals(0, august.figures.activities)
        assertNotNull(august.emptyFr)
        val allMoments = chrono.flatMap { it.moments }
        assertEquals(1, allMoments.count { it.kind == MomentKind.BEGINNING })
        assertEquals(LocalDate.of(2023, 9, 2), allMoments.single { it.kind == MomentKind.RETURN }.day)
        assertTrue("des records de charge réels", allMoments.count { it.kind == MomentKind.RECORD_LOAD } >= 50)
        assertTrue(allMoments.any { it.kind == MomentKind.RECORD_DISTANCE })
        assertTrue(allMoments.any { it.kind == MomentKind.RECORD_TEST })
        assertEquals(5, Chapters.moments(w).count { it.kind == MomentKind.GOAL })
        assertTrue(b.memories.isNotEmpty())
        // Lecture déterministe : deux livres identiques, partie pour partie (aucune fuite d'un état antérieur).
        assertEquals(b, Chapters.book(w))
    }

    @Test fun shareFrNeverCarriesTheBodyOnTheFiveYearBook() {
        val w = fiveYearWorld(fiveYearJournal())
        val b = Chapters.book(w)
        val chapters = b.years.flatMap { it.months } + b.years.map { it.chapter }
        for (c in chapters) {
            val text = Chapters.shareFr(c)
            assertFalse(text.contains("sollicitation", true))
            assertFalse(text.contains("douleur", true))
            assertFalse(text.contains("santé", true))
            for ((region, _) in c.body) assertFalse("la région estimée « $region » ne part pas", text.contains(region))
            assertTrue(text.endsWith("Composé par Programme Sport depuis mon journal."))
        }
    }

    // ── Bords de mois, d'année et changements d'heure ────────────────────────────────────────────────────────────

    @Test fun monthYearAndDaylightBoundariesKeepTheLocalDay() {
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
        )
        // Séance close à cheval sur minuit et sur le changement de mois : commencée le 30 septembre à 23:57,
        // une série le 30 à 23:58, une série le 1er octobre à 00:01, close à 00:10.
        val crossT = ts(LocalDate.of(2026, 9, 30), 23, 57)
        val crossSets = listOf(
            SetResult("cross-s1", "st", "back_squat", Block.MAIN, 1, crossT + 60_000L, Load(LoadKind.BAR_TOTAL, 60.0), reps = 5),
            SetResult("cross-s2", "st", "back_squat", Block.MAIN, 2, crossT + 240_000L, Load(LoadKind.BAR_TOTAL, 60.0), reps = 5),
        )
        val cross = Session("cross", Plan("p-cross", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 2, 5, rest = 120, instruction = "", purpose = ""))),
            crossT, null, actual = crossSets, finished = crossT + 780_000L)
        val crossAct = Activity("cross", "strength", crossT, zone.id, 780, sources = src(crossT), sets = crossSets)
        val w = SelfWorld(acts + crossAct, listOf(cross), emptyList(), emptyList(), anatomy = AnatomyV2.default.exercises, now = nowD, zone = zone)
        val b = Chapters.book(w)
        assertEquals(listOf(2027, 2026), b.years.map { it.year })
        val mar = b.month("m-2026-03")!!
        assertEquals("le jour du passage à l'heure d'été reste un jour local", 3, mar.figures.activities)
        val sep = b.month("m-2026-09")!!
        assertEquals(3, sep.figures.activities) // les deux dernières secondes de septembre + la séance commencée à 23:57
        assertEquals("la séance compte au mois de son début", listOf("cross"), sep.signatures)
        assertEquals(1, sep.figures.sessionsClosed)
        val oct = b.month("m-2026-10")!!
        assertEquals("la première milliseconde d'octobre ouvre octobre", 3, oct.figures.activities)
        assertTrue(oct.signatures.isEmpty())
        assertEquals(1, b.month("m-2026-12")!!.figures.activities)
        assertEquals(1, b.month("m-2027-01")!!.figures.activities)
        assertEquals("l'année commence au mois du premier fait", LocalDate.of(2026, 3, 1), b.years.last().chapter.from)
        assertEquals(10, b.years.last().chapter.figures.activities)
        assertEquals(1, b.years.first().chapter.figures.activities)
        // Le corps de chaque chapitre reste exactement celui que DigitalBody calcule sur le journal entier :
        // la séance à cheval alimente le corps d'octobre par sa série du 1er, sa signature restant en septembre.
        for (c in b.years.flatMap { it.months } + b.years.map { it.chapter }) {
            val direct = DigitalBody.scene(w, BodyLayer.LOAD, BodyWindow(BodySpan.MONTH, c.until, c.from), false)
            assertEquals("corps de ${c.id}", direct.readings.take(3).map { it.nameFr to "${it.valueFr} ${it.detailFr}" }, c.body)
            assertEquals("soulignés de ${c.id}", direct.highlights, c.bodyHighlights)
        }
    }

    // ── Pause longue, mois vides, reprise ────────────────────────────────────────────────────────────────────────

    @Test fun aLongPauseKeepsItsEmptyMonthsAndNamesTheReturn() {
        val start = LocalDate.of(2026, 6, 1) // un lundi
        val streak = (0 until 5).flatMap { wk -> listOf(run("w$wk-a", start.plusWeeks(wk.toLong()), 5.0), run("w$wk-b", start.plusWeeks(wk.toLong()).plusDays(3), 5.0)) }
        val last = run("last", LocalDate.of(2026, 8, 20), 5.0)
        val back = run("back", LocalDate.of(2026, 10, 10), 5.0)
        val b = Chapters.book(world(streak + last + back))
        assertEquals("5 semaines d'affilée", b.periods.single { it.kind == PeriodKind.STREAK }.titleFr)
        // Deux pauses d'au moins 21 jours existent ici : après la régularité (3 juillet → 20 août),
        // puis avant la reprise d'octobre (21 août → 10 octobre). Aucune n'est inventée ni fusionnée.
        val pauses = b.periods.filter { it.kind == PeriodKind.PAUSE }
        assertEquals(2, pauses.size)
        val pause = pauses[1] // celle qui couvre septembre
        assertEquals(LocalDate.of(2026, 8, 21), pause.from)
        assertEquals(LocalDate.of(2026, 10, 10), pause.until)
        val september = b.month("m-2026-09")!!
        assertEquals(0, september.figures.activities)
        assertEquals("Pause", september.kickerFr)
        assertEquals("Aucune activité enregistrée sur cette période.", september.emptyFr)
        assertEquals(listOf(pause), september.periods)
        val october = b.month("m-2026-10")!!
        assertEquals("Reprise", october.kickerFr)
        assertEquals(listOf(LocalDate.of(2026, 10, 10)), october.moments.filter { it.kind == MomentKind.RETURN }.map { it.day })
        // Le mois en cours sans rien se dit « pour l'instant » ; une pause jamais refermée n'est pas annoncée :
        // sans activité après le 20 août, la seule pause est celle, réelle, close le 20 août par « last ».
        val ongoing = Chapters.book(world(streak + last))
        val current = ongoing.month("m-2026-10")!!
        assertEquals(0, current.figures.activities)
        assertEquals("Rien d'enregistré pour l'instant ce mois-ci.", current.emptyFr)
        assertNull(current.kickerFr)
        assertEquals(listOf(LocalDate.of(2026, 7, 3) to LocalDate.of(2026, 8, 20)),
            ongoing.periods.filter { it.kind == PeriodKind.PAUSE }.map { it.from to it.until })
    }

    // ── Doublons non qualifiés et ordre stable ───────────────────────────────────────────────────────────────────

    @Test fun unqualifiedDuplicatesStayCountedAndTheOrderStaysStable() {
        val d = LocalDate.of(2026, 9, 15)
        val dupA = run("dup-a", d, 5.0)
        val dupB = run("dup-b", d, 6.0)
        val sZ = strength("zz", d, 60.0) // même milliseconde de début que « aa »
        val sA = strength("aa", d, 65.0)
        val w = world(listOf(dupA, dupB, sZ.second, sA.second), listOf(sA.first, sZ.first))
        val first = Chapters.book(w)
        val september = first.month("m-2026-09")!!
        assertEquals("les doublons non qualifiés restent deux faits distincts", 4, september.figures.activities)
        assertEquals("égalité d'instant : l'ordre du journal fait foi (tri stable)", listOf("aa", "zz"), september.signatures)
        assertEquals(2, september.figures.sessionsClosed)
        assertEquals("relecture identique, même ordre des faits", first, Chapters.book(w))
    }

    // ── Records : strictement mieux seulement, premier repère jamais battu ────────────────────────────────────────

    @Test fun recordsNeedAStrictlyBetterValueAndTheFirstMarkIsNeverBeaten() {
        val sq1 = strength("sq1", LocalDate.of(2026, 1, 5), 60.0)
        val sq2 = strength("sq2", LocalDate.of(2026, 2, 5), 60.0) // égalité : pas un record
        val sq3 = strength("sq3", LocalDate.of(2026, 3, 5), 70.0) // strictement mieux : record
        val fs1 = strength("fs1", LocalDate.of(2026, 2, 6), 100.0, exercise = "front_squat") // autre exercice : jamais comparé à back_squat
        val bw1 = bodyweight("bw1", LocalDate.of(2026, 2, 7)) // poids du corps : aucune charge déclarée, aucun record
        val tests = listOf(
            TestResult("tp1", "pushups", 20.0, ts(LocalDate.of(2026, 1, 7)), true, true),
            TestResult("tp2", "pushups", 20.0, ts(LocalDate.of(2026, 2, 7)), true, true), // égalité : pas mieux
            TestResult("tp3", "pushups", 30.0, ts(LocalDate.of(2026, 3, 7)), true, false), // hors protocole : exclu des records
            TestResult("tp4", "pushups", 25.0, ts(LocalDate.of(2026, 4, 7)), true, true), // mieux que 20 : record
            TestResult("ts1", "sprint_30m", 4.5, ts(LocalDate.of(2026, 2, 8)), true, true, lowerIsBetter = true),
            TestResult("ts2", "sprint_30m", 4.5, ts(LocalDate.of(2026, 3, 8)), true, true, lowerIsBetter = true), // égalité
            TestResult("ts3", "sprint_30m", 4.2, ts(LocalDate.of(2026, 4, 8)), true, true, lowerIsBetter = true), // plus bas : record
        )
        val w = world(listOf(sq1.second, sq2.second, sq3.second, fs1.second, bw1.second), listOf(sq1.first, sq2.first, sq3.first, fs1.first, bw1.first), tests)
        val ms = Chapters.moments(w)
        assertEquals("seule la charge strictement meilleure bat tout l'antérieur", listOf(LocalDate.of(2026, 3, 5)), ms.filter { it.kind == MomentKind.RECORD_LOAD }.map { it.day })
        assertTrue(ms.single { it.kind == MomentKind.RECORD_LOAD }.detailFr.contains("70 kg déclarés"))
        assertEquals("une première fois par exercice, y compris au poids du corps", 3, ms.count { it.kind == MomentKind.FIRST })
        assertEquals(listOf("test-tp4", "test-ts3"), ms.filter { it.kind == MomentKind.RECORD_TEST }.map { it.id })
        assertTrue(ms.single { it.id == "test-tp4" }.detailFr.contains("meilleur que 20"))
        // Le premier repère de chaque chaîne n'est jamais dit « record ».
        assertTrue(ms.none { it.kind == MomentKind.RECORD_TEST && it.id in setOf("test-tp1", "test-ts1") })
        // Un test seul dans son protocole reste une référence, pas un record.
        val alone = Chapters.moments(world(listOf(run("solo", LocalDate.of(2026, 1, 3), 3.0)), tests = listOf(TestResult("t0", "pushups", 20.0, ts(LocalDate.of(2026, 1, 7)), true, true))))
        assertTrue(alone.none { it.kind == MomentKind.RECORD_TEST })
    }

    // ── Recalcul sans fuite d'un état précédent ──────────────────────────────────────────────────────────────────

    @Test fun changingTheJournalRecomputesWithoutLeakingThePreviousState() {
        val s1 = strength("a", LocalDate.of(2026, 8, 3), 60.0)
        val s2 = strength("b", LocalDate.of(2026, 9, 3), 70.0)
        val wA = world(listOf(s1.second, s2.second), listOf(s1.first, s2.first))
        val bookA = Chapters.book(wA)
        assertTrue(bookA.years.flatMap { it.months }.any { c -> c.moments.any { it.kind == MomentKind.RECORD_LOAD } })
        val wB = world(listOf(s1.second), listOf(s1.first))
        val bookB = Chapters.book(wB)
        assertTrue("le record retiré disparaît", bookB.years.flatMap { it.months }.flatMap { it.moments }.none { it.kind == MomentKind.RECORD_LOAD })
        assertTrue(bookB.month("m-2026-09")!!.signatures.isEmpty())
        assertEquals(0, bookB.month("m-2026-09")!!.figures.activities)
        assertEquals("Chapters est sans état : relire A redonne A", bookA, Chapters.book(wA))
    }

    // ── Benchmark informatif (C-18) ─────────────────────────────────────────────────────────────────────────────

    /**
     * Benchmark reproductible et informatif : lecture froide puis lectures répétées de [Chapters.book] sur la fixture
     * déterministe de cinq ans, plus [Chapters.weeks] sur chaque chapitre mensuel, sur la même JVM. Les tailles et
     * l'environnement sont imprimés dans le journal de test. Aucun seuil temporel : la cible documentaire de 250 ms
     * sur S21+ ne se démontre pas sur un runner Linux, et le défilement 60 FPS de la galerie dépend de l'UI.
     */
    @Test fun informativeBenchmarkOfBookAndWeeksOnFiveYears() {
        val j = fiveYearJournal()
        val w = fiveYearWorld(j)
        println("Chapters C-18 — benchmark informatif (aucun seuil CI) : activités=${j.activities.size}, " +
            "séances closes=${j.sessions.count { it.finished != null }}, séries=${j.sessions.sumOf { it.actual.size }}, " +
            "tests=${j.tests.size}, objectifs=${j.goals.size} ; JVM=${System.getProperty("java.version")}, " +
            "${System.getProperty("os.name")}/${System.getProperty("os.arch")} ; cible documentaire : 250 ms sur S21+, " +
            "non démontrable ici ; le 60 FPS de la galerie dépend de l'UI.")
        val coldStart = System.nanoTime()
        val cold = Chapters.book(w)
        val coldMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - coldStart)
        val repeats = (1..5).map {
            val t = System.nanoTime()
            Chapters.book(w)
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t)
        }
        val months = cold.years.flatMap { it.months }
        val weeksStart = System.nanoTime()
        months.forEach { Chapters.weeks(w, it) }
        val weeksMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - weeksStart)
        println("Chapters C-18 — lecture froide ${coldMs} ms ; lectures répétées ${repeats.joinToString("/")} ms ; " +
            "weeks sur ${months.size} chapitres mensuels ${weeksMs} ms ; " +
            "années=${cold.years.size}, moments=${months.sumOf { it.moments.size }}.")
        // Seule garantie testée : les lectures répétées restent identiques, et rien n'est perdu.
        assertEquals(cold, Chapters.book(w))
        assertEquals(j.activities.size, months.sumOf { it.figures.activities })
    }
}
