package com.programmesport.experience.chapters

import com.programmesport.Activity
import com.programmesport.GoalStatus
import com.programmesport.Session
import com.programmesport.experience.body.BodyLayer
import com.programmesport.experience.body.BodySpan
import com.programmesport.experience.body.BodyWindow
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.timeline.Lane
import com.programmesport.experience.timeline.LifeTimeline
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale

/**
 * P10 — LES CHAPITRES. L'histoire sportive d'une personne, découpée en mois et en années, composée seulement depuis le
 * journal réel : activités observées, séances guidées closes, tests enregistrés, objectifs marqués atteints. Rien n'est
 * extrapolé : un record est une charge, une distance ou un test **meilleurs que tout ce qui précède dans le journal**,
 * jamais une estimation ; une durée inconnue est comptée comme inconnue ; le corps reste une estimation et le dit.
 *
 * Les périodes significatives sont des faits de calendrier, nommés sans jugement : une **régularité** (au moins
 * [STREAK_WEEKS] semaines d'affilée à [STREAK_PER_WEEK] activités ou plus), une **pause** (au moins [PAUSE_DAYS] jours
 * sans activité) et la **reprise** qui la suit.
 *
 * Pur : aucune lecture ni écriture ailleurs que dans l'instantané [SelfWorld].
 *
 * C-18 : cinq ans de journal ne sont préparés qu'une fois par lecture ([Prepared] : jours locaux, séances closes,
 * regroupements par période) ; chaque chapitre découpe cette préparation au lieu de rescanner les mêmes activités,
 * moments et séances. Aucun cache persistant : la projection optionnelle du propriétaire réutilise seulement les périodes dont les sources sont inchangées.
 */
enum class MomentKind(val labelFr: String) {
    FIRST("Première fois"), RECORD_LOAD("Charge record"), RECORD_DISTANCE("Plus longue sortie"), RECORD_TEST("Test record"),
    GOAL("Objectif atteint"), RETURN("Reprise"), BEGINNING("Le début"),
}

/** Un accomplissement réel, daté, sourcé, qui ouvre son objet. */
data class Moment(
    val id: String,
    val kind: MomentKind,
    val day: LocalDate,
    val titleFr: String,
    val detailFr: String,
    val sourceFr: String,
    val node: SelfNode?,
)

enum class PeriodKind(val labelFr: String) { STREAK("Régularité"), PAUSE("Pause") }

/** Une période significative : [until] exclu. */
data class SignificantPeriod(val kind: PeriodKind, val from: LocalDate, val until: LocalDate, val titleFr: String, val detailFr: String)

data class LaneCount(val lane: Lane, val count: Int)

/** Ce qu'un chapitre contient. Toutes les grandeurs sont comptées dans le journal ; `null` veut dire « aucune donnée ». */
data class ChapterFigures(
    val activities: Int,
    val activeDays: Int,
    val knownSeconds: Long?,
    val unknownDuration: Int,
    val distanceM: Double?,
    val lanes: List<LaneCount>,
    val sessionsClosed: Int,
)

enum class ChapterScale { MONTH, YEAR }

data class Chapter(
    val id: String,
    val scale: ChapterScale,
    val from: LocalDate,
    val until: LocalDate,
    val titleFr: String,
    /** La période significative qui marque ce chapitre, s'il y en a une ; sinon `null` (aucun titre inventé). */
    val kickerFr: String?,
    val figures: ChapterFigures,
    val moments: List<Moment>,
    val periods: List<SignificantPeriod>,
    /** Les séances guidées closes (identifiants), pour leurs signatures. */
    val signatures: List<String>,
    /** Régions les plus sollicitées : estimation, avec sa nature. */
    val body: List<Pair<String, String>>,
    val bodyHighlights: Map<String, Float>,
    val comparedFr: String?,
    /** Une phrase qui raconte le chapitre, composée uniquement des faits ci-dessus. */
    val storyFr: String,
    val emptyFr: String?,
)

data class YearShelf(val year: Int, val chapter: Chapter, val months: List<Chapter>)

/** Un souvenir : ce qui s'est passé à la même date, un mois, un an ou plusieurs ans plus tôt. */
data class Memory(val id: String, val offsetFr: String, val day: LocalDate, val titleFr: String, val detailFr: String, val node: SelfNode?)

data class ChapterBook(
    val years: List<YearShelf>,
    val periods: List<SignificantPeriod>,
    val memories: List<Memory>,
    val firstDay: LocalDate?,
    val emptyFr: String?,
) {
    fun month(id: String): Chapter? = years.flatMap { it.months }.firstOrNull { it.id == id } ?: years.firstOrNull { it.chapter.id == id }?.chapter
}

object Chapters {
    const val STREAK_WEEKS = 4
    const val STREAK_PER_WEEK = 2
    const val PAUSE_DAYS = 21
    private val FR = Locale.FRENCH
    private val DAY = DateTimeFormatter.ofPattern("d MMMM", FR)
    private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)

    fun monthFr(m: YearMonth): String = m.month.getDisplayName(TextStyle.FULL_STANDALONE, FR).replaceFirstChar { it.uppercase() } + " ${m.year}"
    private fun monthOnlyFr(m: YearMonth) = m.month.getDisplayName(TextStyle.FULL_STANDALONE, FR)
    private fun plural(n: Int, one: String, many: String = one + "s") = "$n " + if (n > 1) many else one
    private fun num(v: Double) = if (v == Math.rint(v)) v.toLong().toString() else "%.1f".format(FR, v)

    /** Les faits datés du journal : activités observées (une séance close a la même identité que son activité). */
    private fun facts(w: SelfWorld): List<Activity> = w.facts.sortedBy { it.at }

    /**
     * La préparation unique d'une lecture (C-18) : jours locaux des faits, première activité de chaque jour, séances
     * closes triées par début, séances regroupées par mois et par année **de leurs séries réelles**. Les chapitres
     * découpent ensuite ces structures ; plus rien ne reconvertit ni ne retrace le journal entier. L'ordre du journal
     * est partout conservé (listes, tris stables), pour que les résultats restent exactement ceux d'avant.
     */
    private class Prepared(w: SelfWorld, val facts: List<Activity>) {
        /** Jours locaux parallèles aux faits ; triés par instant, ils sont non décroissants. */
        private val lanes = HashMap<String, Lane>()
        fun lane(sport: String): Lane = lanes.getOrPut(sport) { Lane.of(sport) }
        val days: List<LocalDate> = facts.map { w.day(it.at) }
        val daysIncreasing: Boolean = days.zipWithNext().all { (a, b) -> !a.isAfter(b) }
        /** Première activité de chaque jour dans l'ordre des faits (la plus précoce quand ils sont triés). */
        val firstByDay: Map<LocalDate, Activity> = buildMap {
            facts.forEachIndexed { i, a -> val d = days[i]; if (!containsKey(d)) put(d, a) }
        }
        /** Séances closes triées par début (tri stable : les égalités gardent l'ordre du journal). */
        val closedSessions: List<Session> = w.sessions.filter { it.finished != null }.sortedBy { it.started }
        val closedDays: List<LocalDate> = closedSessions.map { w.day(it.started) }
        val closedIds: Set<String> = closedSessions.mapTo(HashSet()) { it.id }
        /** Séances ayant au moins une série dans le mois / l'année, à l'ordre du journal près. */
        val sessionsBySetMonth: Map<YearMonth, List<Session>>
        val sessionsBySetYear: Map<Int, List<Session>>

        init {
            val byMonth = HashMap<YearMonth, MutableList<Session>>()
            val byYear = HashMap<Int, MutableList<Session>>()
            for (s in w.sessions) {
                val years = HashSet<Int>()
                s.actual.map { YearMonth.from(w.day(it.at)) }.toSortedSet().forEach { m ->
                    byMonth.getOrPut(m) { ArrayList() }.add(s)
                    if (years.add(m.year)) byYear.getOrPut(m.year) { ArrayList() }.add(s)
                }
            }
            sessionsBySetMonth = byMonth
            sessionsBySetYear = byYear
        }
    }

    /** Premier indice dont le jour est supérieur ou égal à [d] (jours non décroissants). */
    private fun lowerBound(days: List<LocalDate>, d: LocalDate): Int {
        var lo = 0
        var hi = days.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (days[mid].isBefore(d)) lo = mid + 1 else hi = mid
        }
        return lo
    }

    /** Owner-local derived projection. Each period is reused only while all of its source inputs
     * are equal. A correction, deletion, catalogue or time-zone change is never served as fresh.
     * No journal data is persisted here and no history window is truncated. */
    class Projection {
        private val chapters = HashMap<String, Pair<List<Any?>, Chapter>>()
        private val visited = HashSet<String>()
        private var catalogue: Any? = null
        private var pack: Any? = null
        private var zone: Any? = null
        @Synchronized fun update(w: SelfWorld): ChapterBook {
            if (catalogue !== w.anatomy || pack !== w.pack || zone != w.zone) chapters.clear()
            catalogue = w.anatomy; pack = w.pack; zone = w.zone
            visited.clear()
            val book = bookPrepared(w, this)
            chapters.keys.retainAll(visited)
            return book
        }
        internal fun chapter(id: String, key: List<Any?>, create: () -> Chapter): Chapter {
            visited += id
            return chapters[id]?.takeIf { it.first == key }?.second
                ?: create().also { chapters[id] = key to it }
        }
    }

    fun book(w: SelfWorld): ChapterBook = bookPrepared(w, null)

    private fun bookPrepared(w: SelfWorld, projection: Projection?): ChapterBook {
        val facts = facts(w)
        val p = Prepared(w, facts)
        val first = (p.days + w.tests.map { w.day(it.at) }).minOrNull()
            ?: return ChapterBook(emptyList(), emptyList(), emptyList(), null,
                "Aucun chapitre encore : ils s'écrivent à partir de ta première activité enregistrée. Rien n'est inventé pour remplir la page.")
        val periods = periodsFromDays(p.days)
        val moments = momentsPrepared(w, p, periods)
        val today = w.today
        val months = generateSequence(YearMonth.from(first)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(today)) }.toList()
        val monthChapters = months.map { m -> chapter(w, p, moments, periods, m.atDay(1), m.plusMonths(1).atDay(1), ChapterScale.MONTH, monthFr(m), "m-$m", projection) }
        val withCompare = monthChapters.mapIndexed { i, c -> if (i == 0) c else c.copy(comparedFr = compareFr(c, monthChapters[i - 1], monthOnlyFr(YearMonth.from(monthChapters[i - 1].from)))) }
        val years = withCompare.groupBy { it.from.year }.toSortedMap(compareByDescending { it }).map { (y, ms) ->
            val from = maxOf(LocalDate.of(y, 1, 1), first.withDayOfMonth(1))
            var year = chapter(w, p, moments, periods, from, LocalDate.of(y + 1, 1, 1), ChapterScale.YEAR, "$y", "y-$y", projection)
            // L'année retient ses moments les plus rares d'abord : débuts, objectifs, records de test, reprises, puis le reste.
            year = year.copy(moments = year.moments.sortedWith(compareBy({ rank(it.kind) }, { it.day })).take(8),
                kickerFr = peakFr(ms) ?: year.kickerFr)
            YearShelf(y, year, ms.reversed())
        }
        return ChapterBook(years, periods, memoriesPrepared(w, p), first, null)
    }

    private fun rank(k: MomentKind) = when (k) { MomentKind.BEGINNING -> 0; MomentKind.GOAL -> 1; MomentKind.RECORD_TEST -> 2; MomentKind.RETURN -> 3
        MomentKind.RECORD_DISTANCE -> 4; MomentKind.RECORD_LOAD -> 5; MomentKind.FIRST -> 6 }

    private fun peakFr(months: List<Chapter>): String? {
        val best = months.maxByOrNull { it.figures.activities }?.takeIf { it.figures.activities > 0 } ?: return null
        if (months.count { it.figures.activities == best.figures.activities } > 1) return null
        return "Mois le plus actif : ${monthOnlyFr(YearMonth.from(best.from))} (${plural(best.figures.activities, "activité")})"
    }

    private fun compareFr(c: Chapter, prev: Chapter, prevFr: String): String? {
        val d = c.figures.activities - prev.figures.activities
        if (c.figures.activities == 0 && prev.figures.activities == 0) return null
        return when {
            d > 0 -> "${plural(d, "activité")} de plus qu'en $prevFr"
            d < 0 -> "${plural(-d, "activité")} de moins qu'en $prevFr"
            else -> "Autant d'activités qu'en $prevFr"
        }
    }

    private fun chapter(w: SelfWorld, p: Prepared, moments: List<Moment>, periods: List<SignificantPeriod>,
                        from: LocalDate, until: LocalDate, scale: ChapterScale, titleFr: String, id: String, projection: Projection?): Chapter {
        // Rare historical midnight rollbacks can move the local date backwards
        // across a month boundary despite sorted instants (Goose Bay, 2009-11-01).
        // Keep the original stable filter in that case; binary bounds require ordered days.
        val (inside, insideDays) = if (p.daysIncreasing) {
            val lo = lowerBound(p.days, from)
            val hi = maxOf(lowerBound(p.days, until), lo)
            p.facts.subList(lo, hi) to p.days.subList(lo, hi)
        } else {
            val indices = p.days.indices.filter { !p.days[it].isBefore(from) && p.days[it].isBefore(until) }
            indices.map { p.facts[it] } to indices.map { p.days[it] }
        }
        val closed = p.closedSessions.filterIndexed { i, _ -> !p.closedDays[i].isBefore(from) && p.closedDays[i].isBefore(until) }
        val ms = moments.filter { !it.day.isBefore(from) && it.day.isBefore(until) }
        val ps = periods.filter { it.from.isBefore(until) && it.until.isAfter(from) }
        val bodySessions = if (scale == ChapterScale.MONTH) p.sessionsBySetMonth[YearMonth.from(from)].orEmpty()
        else p.sessionsBySetYear[from.year].orEmpty()
        fun compose(): Chapter {
            val secs = inside.mapNotNull { (it.activeDuration ?: it.duration)?.takeIf { s -> s > 0 } }
            val dist = inside.mapNotNull { it.distanceM?.takeIf { d -> d > 0 } }
            // Séances closes du chapitre : déjà triées par début dans la préparation (tri stable, même ordre qu'avant).
            val figures = ChapterFigures(inside.size, insideDays.distinct().size, secs.takeIf { it.isNotEmpty() }?.sum(),
                inside.size - secs.size, dist.takeIf { it.isNotEmpty() }?.sum(),
                inside.groupingBy { p.lane(it.sport) }.eachCount().map { LaneCount(it.key, it.value) }.sortedByDescending { it.count }, closed.size)
            // Les moments sont déjà triés par jour : le filtre conserve leur ordre.
            // Le corps reste calculé par DigitalBody sur la fenêtre exacte, depuis un monde réduit aux seules séances qui ont
            // au moins une série dans la période : mêmes séries, itérées dans le même ordre, donc la même scène à l'identique
            // (DigitalBody filtre lui-même par la fenêtre ; les séances hors période n'y contribuaient de toute façon pas).
            val scene = DigitalBody.scene(w.copy(sessions = bodySessions), BodyLayer.LOAD, BodyWindow(BodySpan.MONTH, until, from), false)
            val body = scene.readings.take(3).map { it.nameFr to "${it.valueFr} ${it.detailFr}" }
            val kicker = ps.firstOrNull { it.kind == PeriodKind.STREAK }?.let { "Régularité" }
                ?: ms.firstOrNull { it.kind == MomentKind.RETURN }?.let { "Reprise" }
                ?: ms.firstOrNull { it.kind == MomentKind.BEGINNING }?.let { "Le début" }
                ?: ps.firstOrNull { it.kind == PeriodKind.PAUSE && !it.from.isAfter(from) && !it.until.isBefore(until) }?.let { "Pause" }
            val empty = if (inside.isEmpty()) {
                if (until.isAfter(w.today)) {
                    if (scale == ChapterScale.YEAR) "Rien d'enregistré pour l'instant cette année."
                    else "Rien d'enregistré pour l'instant ce mois-ci."
                } else "Aucune activité enregistrée sur cette période."
            } else null
            return Chapter(id, scale, from, until, titleFr, kicker, figures, ms, ps, closed.map { it.id }, body, scene.highlights, null,
                storyFr(figures, ms, body), empty)
        }
        // Empty wording depends on whether the calendar period has ended, not the current clock tick.
        val key = listOf(from, until, scale, titleFr, inside, insideDays, closed, ms, ps, bodySessions,
            until.isAfter(w.today))
        return projection?.chapter(id, key, ::compose) ?: compose()
    }

    /** Le récit : des phrases courtes, chacune adossée à un nombre du chapitre ou à un moment réel. */
    private fun storyFr(f: ChapterFigures, ms: List<Moment>, body: List<Pair<String, String>>): String {
        if (f.activities == 0) return "Page blanche : aucune activité enregistrée."
        val parts = mutableListOf<String>()
        parts += "${plural(f.activities, "activité")} sur ${plural(f.activeDays, "jour")}"
        f.lanes.firstOrNull()?.let { if (f.lanes.size > 1) parts += "surtout ${it.lane.labelFr.lowercase()} (${it.count})" }
        f.distanceM?.let { parts += LifeTimeline.distanceFr(it) + " parcourus" }
        val records = ms.count { it.kind in setOf(MomentKind.RECORD_LOAD, MomentKind.RECORD_DISTANCE, MomentKind.RECORD_TEST) }
        if (records > 0) parts += plural(records, "record")
        body.firstOrNull()?.let { parts += "${it.first.lowercase()} en tête de la sollicitation estimée" }
        return parts.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
    }

    // ── Périodes significatives ──────────────────────────────────────────────────────────────────────────────────────

    private fun weekStart(d: LocalDate) = d.minusDays((d.dayOfWeek.value - 1).toLong())

    fun periods(w: SelfWorld, facts: List<Activity> = facts(w)): List<SignificantPeriod> = periodsFromDays(facts.map { w.day(it.at) })

    private fun periodsFromDays(factDays: List<LocalDate>): List<SignificantPeriod> {
        val days = factDays.sorted()
        if (days.isEmpty()) return emptyList()
        val out = mutableListOf<SignificantPeriod>()
        // Régularité : semaines ISO consécutives à STREAK_PER_WEEK activités ou plus.
        val perWeek = days.groupingBy(::weekStart).eachCount()
        var run = mutableListOf<LocalDate>()
        fun flush() {
            if (run.size >= STREAK_WEEKS) {
                val n = run.sumOf { perWeek[it] ?: 0 }
                out += SignificantPeriod(PeriodKind.STREAK, run.first(), run.last().plusDays(7), "${run.size} semaines d'affilée",
                    "Au moins $STREAK_PER_WEEK activités chaque semaine, ${plural(n, "activité")} en tout, du ${DAY.format(run.first())} au ${DAY_YEAR.format(run.last().plusDays(6))}.")
            }
            run = mutableListOf()
        }
        perWeek.keys.sorted().forEach { wk ->
            if ((perWeek[wk] ?: 0) < STREAK_PER_WEEK) { flush(); return@forEach }
            if (run.isNotEmpty() && run.last().plusDays(7) != wk) flush()
            run += wk
        }
        flush()
        // Pauses : au moins PAUSE_DAYS jours entre deux activités ; la pause en cours n'est dite qu'à partir d'aujourd'hui.
        val distinct = days.distinct()
        distinct.zipWithNext().forEach { (a, b) ->
            val gap = ChronoUnit.DAYS.between(a, b) - 1
            if (gap >= PAUSE_DAYS) out += SignificantPeriod(PeriodKind.PAUSE, a.plusDays(1), b, "${plural(gap.toInt(), "jour")} sans activité",
                "Entre le ${DAY.format(a)} et le ${DAY_YEAR.format(b)}, rien n'est enregistré. Le journal ne dit pas pourquoi.")
        }
        return out.sortedBy { it.from }
    }

    // ── Moments ──────────────────────────────────────────────────────────────────────────────────────────────────────

    fun moments(w: SelfWorld, facts: List<Activity> = facts(w), periods: List<SignificantPeriod> = periods(w, facts)): List<Moment> =
        momentsPrepared(w, Prepared(w, facts), periods)

    private fun momentsPrepared(w: SelfWorld, p: Prepared, periods: List<SignificantPeriod>): List<Moment> {
        val out = mutableListOf<Moment>()
        p.facts.firstOrNull()?.let { a ->
            out += Moment("begin", MomentKind.BEGINNING, p.days.first(), "Ta première activité enregistrée", "${SportNames.fr(a.sport)}, le ${DAY_YEAR.format(p.days.first())}.",
                "Journal", node(p.closedIds, a))
        }
        periods.filter { it.kind == PeriodKind.PAUSE }.forEach { period ->
            val a = p.firstByDay[period.until] ?: return@forEach
            out += Moment("return-${a.id}", MomentKind.RETURN, period.until, "Reprise après ${ChronoUnit.DAYS.between(period.from, period.until)} jours",
                "${SportNames.fr(a.sport)}, le ${DAY.format(period.until)}.", "Journal", node(p.closedIds, a))
        }
        out += loadRecords(w)
        out += distanceRecords(w, p.closedIds, p.facts, p::lane)
        out += testRecords(w)
        w.goals.filter { it.status == GoalStatus.COMPLETE }.forEach { g ->
            out += Moment("goal-${g.id}", MomentKind.GOAL, w.day(g.modified), g.name, "Marqué atteint le ${DAY_YEAR.format(w.day(g.modified))}.",
                "Objectif · date du changement de statut", SelfNode.Goal(g.id))
        }
        return out.sortedBy { it.day }
    }

    private fun node(closedIds: Set<String>, a: Activity): SelfNode =
        if (a.id in closedIds) SelfNode.Session(a.id) else SelfNode.Activity(a.id)

    /**
     * Charges : par exercice et par mois, la plus lourde série déclarée, si elle dépasse toutes les séries antérieures
     * du même exercice (il en faut au moins une). La première série chargée d'un exercice est une « première fois ».
     */
    private fun loadRecords(w: SelfWorld): List<Moment> {
        val sets = w.sessions.filter { it.finished != null }.flatMap { s -> s.actual.map { s to it } }.sortedBy { it.second.at }
        val out = mutableListOf<Moment>()
        sets.groupBy { it.second.exercise }.forEach { (ex, list) ->
            val name = w.exerciseFr(ex)
            val first = list.first()
            out += Moment("first-$ex", MomentKind.FIRST, w.day(first.second.at), name, "Première série enregistrée de cet exercice.",
                "Journal de séance", SelfNode.Session(first.first.id))
            var best: Double? = null
            list.filter { it.second.load.kg != null }.groupBy { YearMonth.from(w.day(it.second.at)) }.toSortedMap().forEach { (_, inMonth) ->
                val top = inMonth.maxBy { it.second.load.kg!! }
                val kg = top.second.load.kg!!
                val before = best
                if (before != null && kg > before) out += Moment("load-$ex-${top.second.id}", MomentKind.RECORD_LOAD, w.day(top.second.at), name,
                    "${num(kg)} kg déclarés${top.second.reps?.let { " × $it" } ?: ""}, au-dessus de ${num(before)} kg, ton meilleur avant.",
                    "Journal de séance · charge déclarée", SelfNode.SetRecord(top.first.id, top.second.id))
                best = maxOf(before ?: kg, kg)
            }
        }
        return out
    }

    /** Distances : par famille (course, marche, vélo, nage), la plus longue sortie si elle dépasse toutes les précédentes. */
    private fun distanceRecords(w: SelfWorld, closedIds: Set<String>, facts: List<Activity>, lane: (String) -> Lane): List<Moment> {
        val out = mutableListOf<Moment>()
        facts.filter { (it.distanceM ?: 0.0) > 0 }.groupBy { lane(it.sport) }.forEach { (lane, list) ->
            var best: Double? = null
            list.forEach { a ->
                val d = a.distanceM!!
                val before = best
                if (before != null && d > before) out += Moment("dist-${a.id}", MomentKind.RECORD_DISTANCE, w.day(a.at), "${lane.labelFr} · ${LifeTimeline.distanceFr(d)}",
                    "Plus longue que toutes tes sorties de ${lane.labelFr.lowercase()} précédentes (${LifeTimeline.distanceFr(before)}).",
                    "Distance enregistrée", node(closedIds, a))
                best = maxOf(before ?: d, d)
            }
        }
        return out
    }

    /** Tests : un résultat au protocole respecté, meilleur que tous les précédents du même protocole. */
    private fun testRecords(w: SelfWorld): List<Moment> {
        val out = mutableListOf<Moment>()
        // A version or direction change starts a distinct measurement series; the first
        // result in that series is evidence, never a record against an incompatible test.
        w.tests.filter { it.respected }.sortedBy { it.at }
            .groupBy { Triple(it.protocol, it.version, it.lowerIsBetter) }.forEach { (key, list) ->
            val p = key.first
            var best: Double? = null
            list.forEach { t ->
                val before = best
                val better = before != null && if (t.lowerIsBetter) t.value < before else t.value > before
                if (better) out += Moment("test-${t.id}", MomentKind.RECORD_TEST, w.day(t.at), w.testFr(p),
                    "${num(t.value)}, meilleur que ${num(before!!)} jusque-là (protocole respecté).", "Test enregistré", SelfNode.Test(t.id))
                best = if (before == null) t.value else if (t.lowerIsBetter) minOf(before, t.value) else maxOf(before, t.value)
            }
        }
        return out
    }

    // ── Souvenirs ────────────────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Ce jour-là : les activités du même jour il y a un mois, puis il y a un an, deux ans… (à trois jours près pour les
     * années, dit comme tel). Au plus un souvenir par écart ; aucun souvenir si le journal n'a rien à cette date.
     */
    fun memories(w: SelfWorld, facts: List<Activity> = facts(w)): List<Memory> = memoriesPrepared(w, Prepared(w, facts))

    private fun memoriesPrepared(w: SelfWorld, p: Prepared): List<Memory> {
        val today = w.today
        val out = mutableListOf<Memory>()
        // Jours non décroissants (faits triés par instant) : la fenêtre [cible ± tolérance] se découpe par recherche
        // bornée ; sinon (faits passés non triés par un appel public), balayage complet comme avant. Dans les deux cas,
        // la première activité la plus proche gagne, à score égal la première rencontrée : même choix qu'avant.
        fun pick(target: LocalDate, tolerance: Long): Activity? {
            var best: Activity? = null
            var bestScore = Long.MAX_VALUE
            if (p.daysIncreasing) {
                var i = lowerBound(p.days, target.minusDays(tolerance))
                while (i < p.days.size && !p.days[i].isAfter(target.plusDays(tolerance))) {
                    val score = kotlin.math.abs(ChronoUnit.DAYS.between(target, p.days[i])) * 10 + if (p.facts[i].distanceM != null) 0 else 1
                    if (score < bestScore) { bestScore = score; best = p.facts[i] }
                    i++
                }
            } else {
                for (i in p.facts.indices) {
                    val delta = kotlin.math.abs(ChronoUnit.DAYS.between(target, p.days[i]))
                    if (delta > tolerance) continue
                    val score = delta * 10 + if (p.facts[i].distanceM != null) 0 else 1
                    if (score < bestScore) { bestScore = score; best = p.facts[i] }
                }
            }
            return best
        }
        fun memory(a: Activity, offsetFr: String, target: LocalDate) {
            val d = w.day(a.at)
            val near = ChronoUnit.DAYS.between(target, d).let { if (it == 0L) "" else " (à ${plural(kotlin.math.abs(it).toInt(), "jour")} près)" }
            val detail = listOfNotNull((a.activeDuration ?: a.duration)?.takeIf { it > 0 }?.let(LifeTimeline::durationFr),
                a.distanceM?.takeIf { it > 0 }?.let(LifeTimeline::distanceFr), a.sets.takeIf { it.isNotEmpty() }?.let { plural(it.size, "série") })
                .joinToString(" · ").ifEmpty { "durée inconnue" }
            out += Memory("mem-${a.id}", offsetFr + near, d, "${SportNames.fr(a.sport)}, le ${DAY_YEAR.format(d)}", detail, node(p.closedIds, a))
        }
        pick(today.minusMonths(1), 0)?.let { memory(it, "Il y a un mois", today.minusMonths(1)) }
        for (y in 1..10) {
            val target = today.minusYears(y.toLong())
            if (p.facts.isNotEmpty() && target.isBefore(p.days.first().minusDays(3))) break
            pick(target, 3)?.let { memory(it, if (y == 1) "Il y a un an" else "Il y a $y ans", target) }
        }
        return out.distinctBy { it.id }
    }

    /**
     * Ce qu'un chapitre montre quand on le partage : le récit, les chiffres et les moments. Jamais le corps (une
     * estimation), ni douleur, ni mesure de santé, ni note : ce texte quitte l'application.
     */
    fun shareFr(c: Chapter): String = buildString {
        append(c.titleFr); c.kickerFr?.let { append(" · ").append(it) }; append('\n')
        // Le récit partagé est recomposé sans le corps : la sollicitation estimée reste dans l'application.
        append(storyFr(c.figures, c.moments, emptyList())).append('\n')
        c.moments.filter { it.kind != MomentKind.FIRST }.take(4).forEach { append("• ").append(it.kind.labelFr).append(" — ").append(it.titleFr).append(" : ").append(it.detailFr).append('\n') }
        append("Composé par Programme Sport depuis mon journal.")
    }

    /** Les semaines ISO du chapitre et leur nombre d'activités, pour le relief du mois (aucune semaine inventée). */
    fun weeks(w: SelfWorld, c: Chapter): List<Pair<String, Int>> {
        // Aucun tri des faits n'est nécessaire : seuls les jours du chapitre comptent, comptés semaine ISO par semaine ISO.
        val facts = w.facts.map { w.day(it.at) }.filter { !it.isBefore(c.from) && it.isBefore(c.until) }
        var wk = weekStart(c.from)
        val out = mutableListOf<Pair<String, Int>>()
        while (wk.isBefore(c.until)) {
            val end = wk.plusDays(7)
            out += "S${wk.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}" to facts.count { !it.isBefore(wk) && it.isBefore(end) }
            wk = end
        }
        return out
    }
}
