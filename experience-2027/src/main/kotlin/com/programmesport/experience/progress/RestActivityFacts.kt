package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityCivilTime
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.ReviewState
import com.programmesport.experience.chart.TimeGaps
import com.programmesport.experience.health.SleepNightInput
import com.programmesport.experience.journal.ActivityOutcome
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * « Repos et activité », côte à côte (PROGRESS-2027 §8) : deux lectures distinctes sur le même
 * calendrier, jamais rapprochées par une causalité. Le côté activité vient du journal sportif
 * canonique (séances accomplies, jours actifs, durées réellement connues) ; le côté repos vient
 * des nuits effectivement reçues de l'archive Santé (une nuit multi-sources compte une seule
 * fois ; la durée fournie par la source et la fenêtre coucher → réveil restent distinctes).
 *
 * « Volume d'entraînement enregistré » signifie exactement : la somme des durées déclarées ou
 * importées des séances observées. Une durée absente ne compte jamais zéro, une séance à relire
 * est exclue du volume et dite ; rien ici n'est un score physiologique, et la simultanéité de
 * deux évolutions ne démontre aucune causalité.
 */
data class RestActivityWeek(val weekStart: LocalDate, val labelFr: String, val activities: Int, val recordedSeconds: Long)

data class RestNightFact(val id: String, val wakeDay: LocalDate, val windowSeconds: Long,
    val providedSeconds: Long?, val providedSourceFr: String?, val sourcesFr: List<String>, val observations: Int) {
    override fun toString() = "RestNightFact(REDACTED)"
}

data class RestGap(val from: LocalDate, val through: LocalDate, val days: Int)

data class RestActivitySide(
    val completedCount: Int, val partialCount: Int, val activeDays: Int,
    /** Somme des durées réellement connues (séances observées hors à relire). */
    val recordedSeconds: Long, val unknownDurationCount: Int, val reviewCount: Int,
    val weeks: List<RestActivityWeek>) {
    /** An empty sum is not an observed zero-duration session. */
    val knownRecordedSeconds: Long? get() = recordedSeconds.takeIf { completedCount + partialCount > unknownDurationCount }
}

data class RestSide(
    val nightsCount: Int, val multiSourceNights: Int, val providedNights: Int,
    val recordedNightsDays: Int, val gaps: List<RestGap>, val latest: RestNightFact?,
    val nights: List<RestNightFact> = emptyList()) {
    val receivedNightsDays: Int get() = recordedNightsDays
}

/** Une case du calendrier commun : ce que ce jour-là porte réellement, sans interprétation. */
data class RestDayCell(val day: LocalDate, val active: Boolean, val night: Boolean, val review: Boolean)

data class RestActivityRead(
    val period: ProgressPeriod, val rangeFr: String,
    val activity: RestActivitySide, val rest: RestSide,
    val days: List<RestDayCell>,
    val notesFr: List<String>,
    val methodFr: String,
) {
    override fun toString() = "RestActivityRead(REDACTED)"
}

object RestActivityFacts {
    private val DATE = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
    private val WEEK = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)

    /** Même règle de relecture que ProgressUniverse (activity à relire : hors volume, dite). */
    private fun needsReview(a: Activity) =
        ActivityFacts.outdoorNeedsReview(a) || a.reviewState == ReviewState.TO_REVIEW || a.conflicts.isNotEmpty()

    /**
     * @param activities journal sportif complet (l'entrée filtre la période et le futur).
     * @param nights nuits déjà lues par le lecteur Santé (une entrée par nuit reçue, sources rapprochées).
     */
    fun of(activities: List<Activity>, nights: List<SleepNightInput>, period: ProgressPeriod,
           today: LocalDate, zone: ZoneId, now: Long, nightsComplete: Boolean = true): RestActivityRead {
        val observed = activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
        val start: LocalDate = period.days?.let { today.minusDays(it - 1) }
            ?: (observed.minOfOrNull { ActivityCivilTime.day(it, zone) } ?: today)
        val inPeriod = observed.filter { ActivityCivilTime.day(it, zone) >= start }
        val review = inPeriod.filter(::needsReview)
        val counted = inPeriod.filterNot(::needsReview)
        val known = counted.mapNotNull { it.duration }
        val unknown = counted.count { it.duration == null }
        val days = counted.map { ActivityCivilTime.day(it, zone) }.distinct().size
        val weeks = counted.groupBy { ActivityCivilTime.day(it, zone).with(java.time.DayOfWeek.MONDAY) }
            .toSortedMap().map { (week, rows) ->
                RestActivityWeek(week, WEEK.format(week), rows.size, rows.mapNotNull { it.duration }.sum())
            }
        val activitySide = RestActivitySide(
            counted.count { it.state == ActivityState.COMPLETED },
            counted.count { ActivityOutcome.of(it.state.name) == ActivityOutcome.PARTIAL },
            days, known.sum(), unknown, review.size, weeks)

        // Une nuit est datée par son jour de réveil ; les nuits hors période ne comptent pas.
        val nightFacts = nights.mapNotNull { n ->
            val wake = n.end.atZone(zone).toLocalDate()
            if (wake < start || wake > today) null
            else RestNightFact(n.id, wake, Duration.between(n.start, n.end).seconds,
                n.providedSeconds?.toLong(), n.providedSourceFr, n.sourcesFr, n.observations)
        }.sortedBy { it.wakeDay }
        val nightDays = nightFacts.map { it.wakeDay }.distinct()
        // Lacune de sommeil : intervalle entre deux réveils reçus supérieur à 3 × la cadence
        // médiane (plancher 3 jours — une nuit manquée de saisie n'est pas une lacune d'arrêt).
        val gapDays = maxOf(TimeGaps.thresholdMillis(nightDays.map { it.toEpochDay() * 86_400_000L }) ?: (3.0 * 86_400_000.0), 3.0 * 86_400_000.0) / 86_400_000.0
        val gaps = ArrayList<RestGap>()
        nightDays.sorted().zipWithNext().forEach { (a, b) ->
            val between = ChronoUnit.DAYS.between(a, b)
            if (between > gapDays) gaps += RestGap(a.plusDays(1), b.minusDays(1), between.toInt() - 1)
        }
        val restSide = RestSide(nightFacts.size, nightFacts.count { it.observations > 1 },
            nightFacts.count { it.providedSeconds != null }, nightDays.size, gaps, nightFacts.lastOrNull(), nightFacts)

        val cells = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }
            .map { day -> RestDayCell(day, counted.any { ActivityCivilTime.day(it, zone) == day },
                day in nightDays, review.any { ActivityCivilTime.day(it, zone) == day }) }.toList()

        val notes = ArrayList<String>()
        if (unknown > 0) notes += "$unknown activité${if (unknown > 1) "s" else ""} sans durée renseignée : jamais comptée zéro."
        if (review.isNotEmpty()) notes += "${review.size} activité${if (review.size > 1) "s" else ""} à relire · exclue${if (review.size > 1) "s" else ""} du volume."
        if (nightsComplete && nightFacts.isEmpty()) notes += "Aucune nuit reçue sur cette période : les sources Santé disponibles restent à ouvrir depuis Santé."
        else {
            if (restSide.multiSourceNights > 0) notes += "${restSide.multiSourceNights} nuit${if (restSide.multiSourceNights > 1) "s" else ""} vue${if (restSide.multiSourceNights > 1) "s" else ""} par plusieurs sources : comptée${if (restSide.multiSourceNights > 1) "s" else ""} une seule fois."
            val missingProvided = restSide.nightsCount - restSide.providedNights
            if (missingProvided > 0) notes += "$missingProvided nuit${if (missingProvided > 1) "s" else ""} sans durée de sommeil fournie : seule la fenêtre coucher → réveil est connue."
            gaps.forEach { g -> notes += "${g.days} jours sans nuit reçue (${DATE.format(g.from)} → ${DATE.format(g.through)})." }
        }
        notes += "Le volume d'entraînement enregistré additionne des durées déclarées ou importées ; il ne dit rien d'une intensité, d'une récupération ou d'une forme."

        return RestActivityRead(period, "${WEEK.format(start)} → ${WEEK.format(today)}", activitySide, restSide, cells, notes,
            "Volume d'entraînement enregistré = somme des durées connues des séances observées. Repos = nuits reçues de Santé, durées fournies par leurs sources.")
    }
}
