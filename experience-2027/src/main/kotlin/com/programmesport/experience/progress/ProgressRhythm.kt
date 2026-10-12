package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.HumanDuration
import com.programmesport.ReviewState
import com.programmesport.experience.journal.ActivityOutcome
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * La régularité, dessinée (Progrès 2027, « compréhension de trajectoire ») : les semaines de la période
 * en colonnes, les jours en lignes, chaque jour actif coloré par la nature de ce qui a été fait. Un jour
 * sans activité **enregistrée** reste vide — l'application ne sait pas si c'était un repos. Ni score, ni
 * série à tenir : on voit le rythme des semaines, et chaque jour se lit.
 */
enum class RhythmKind(val labelFr: String) { ENDURANCE("Endurance"), STRENGTH("Force"), MOBILITY("Mobilité"), OTHER("Autre") }

data class RhythmDay(
    val date: LocalDate,
    /** Dans la période affichée et pas dans le futur : une case existe (vide ou pleine). */
    val shown: Boolean,
    val kinds: List<RhythmKind>,
    val count: Int,
    /** « mardi 7 octobre » */
    val dayFr: String,
    /** Une ligne par activité : « Course · 5 km · 28 min ». */
    val itemsFr: List<String>,
)

data class RhythmWeek(val monday: LocalDate, val days: List<RhythmDay>, val activeDays: Int, val monthFr: String?)

data class RhythmScene(
    val weeks: List<RhythmWeek>,
    val legend: List<RhythmKind>,
    /** « 12 jours actifs sur 91 · 9 semaines sur 13 avec au moins une activité » */
    val summaryFr: String,
    /** Quand la période dépasse ce qui se dessine : « Les 53 dernières semaines de la période. » */
    val scopeFr: String?,
    val descriptionFr: String,
) {
    val activeDays get() = weeks.flatMap { it.days }.filter { it.count > 0 }
}

object ProgressRhythm {
    const val MAX_WEEKS = 53
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
    private val MONTH = DateTimeFormatter.ofPattern("MMM", Locale.FRANCE)

    fun kind(a: Activity): RhythmKind = when {
        a.sport in setOf("run", "ruck", "walk", "hike", "bike", "swim", "row", "ski", "course") -> RhythmKind.ENDURANCE
        a.sport == "strength" || a.sets.isNotEmpty() -> RhythmKind.STRENGTH
        a.sport in setOf("mobility", "yoga", "stretch") -> RhythmKind.MOBILITY
        else -> RhythmKind.OTHER
    }

    private fun sportFr(a: Activity) = when (a.sport) {
        "run" -> "Course"; "ruck" -> "Marche lestée"; "walk" -> "Marche"; "hike" -> "Randonnée"; "bike" -> "Vélo"; "swim" -> "Natation"
        "row" -> "Rameur"; "strength" -> "Renforcement"; "mobility" -> "Mobilité"; else -> if (a.sets.isNotEmpty()) "Séance guidée" else "Activité"
    }

    private fun itemFr(a: Activity): String = listOfNotNull(
        sportFr(a),
        ActivityOutcome.of(a.state.name)?.labelFr?.takeIf { a.state != ActivityState.COMPLETED },
        a.distanceM?.takeIf { it > 0 }?.let { "%.1f km".format(Locale.FRANCE, it / 1000).replace(",0 km", " km") },
        a.duration?.let { HumanDuration.seconds(it) },
        "à relire".takeIf { a.reviewState == ReviewState.TO_REVIEW || a.conflicts.isNotEmpty() },
        ActivityOutcome.CORRECTED_FR.takeIf { a.corrected },
    ).joinToString(" · ")

    /** `null` sans aucune activité réalisée (l'état vide de Progrès le dit déjà). */
    fun of(input: ProgressInputs): RhythmScene? {
        val now = input.now.toEpochMilli()
        val zone: ZoneId = input.zone
        val today = input.now.atZone(zone).toLocalDate()
        val done = input.activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
        if (done.isEmpty()) return null
        val first = done.minOf { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
        val start = input.period.days?.let { today.minusDays(it - 1) } ?: first
        val lastMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val firstMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val allWeeks = generateSequence(firstMonday) { it.plusWeeks(1) }.takeWhile { !it.isAfter(lastMonday) }.toList()
        val weeksShown = allWeeks.takeLast(MAX_WEEKS)
        val byDay = done.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
        var previousMonth: Int? = null
        val weeks = weeksShown.map { monday ->
            val days = (0..6).map { d ->
                val date = monday.plusDays(d.toLong())
                val shown = !date.isBefore(start) && !date.isAfter(today) && !date.isBefore(weeksShown.first())
                val list = if (shown) byDay[date].orEmpty().sortedBy { it.at } else emptyList()
                RhythmDay(date, shown, list.map(::kind).distinct().sortedBy { it.ordinal }, list.size, DAY.format(date), list.map(::itemFr))
            }
            val month = monday.monthValue
            val label = if (month != previousMonth) MONTH.format(monday).removeSuffix(".") else null
            previousMonth = month
            RhythmWeek(monday, days, days.count { it.count > 0 }, label)
        }
        val shownDays = weeks.flatMap { it.days }.filter { it.shown }
        val active = shownDays.count { it.count > 0 }
        val weeksWith = weeks.count { it.activeDays > 0 }
        val most = weeks.maxOf { it.activeDays }
        val summary = listOf(
            "$active jour${if (active > 1) "s" else ""} actif${if (active > 1) "s" else ""} sur ${shownDays.size}",
            "$weeksWith semaine${if (weeksWith > 1) "s" else ""} sur ${weeks.size} avec au moins une activité",
            "au plus $most jour${if (most > 1) "s" else ""} actif${if (most > 1) "s" else ""} dans une semaine",
        ).joinToString(" · ")
        val legend = shownDays.flatMap { it.kinds }.distinct().sortedBy { it.ordinal }
        val scope = if (allWeeks.size > MAX_WEEKS) "Les $MAX_WEEKS dernières semaines de la période." else null
        return RhythmScene(weeks, legend, summary, scope,
            "Régularité, une colonne par semaine : $summary. Un jour sans activité enregistrée reste vide.")
    }
}
