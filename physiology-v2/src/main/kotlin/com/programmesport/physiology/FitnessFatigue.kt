package com.programmesport.physiology

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Forme, fatigue et équilibre : modèle impulsion-réponse en EWMA (METHODES.md §2).
 *
 * La série journalière va du premier jour de séance réalisée à la veille du jour
 * évalué (lecture du matin : la charge du jour n'existe pas encore). Un jour sans
 * séance est une impulsion 0 ; un jour avec séance à charge inconnue n'est ni 0 ni
 * deviné : pas d'impulsion, jour marqué inconnu, confiance réduite.
 */
data class LoadBalance(
    val day: LocalDate,
    val lastLoadDay: LocalDate?,
    val acute: Double?,
    val chronic: Double?,
    val difference: Double?,
    val relative: Double?,
    val confidence: Confidence,
    val reasons: List<String>,
    val used: List<String>,
    val missing: List<String>,
)

object FitnessFatigue {
    const val ACUTE_DAYS = 7
    const val CHRONIC_DAYS = 42

    /** λ = 2/(N+1), Murray et al. 2017. */
    const val ACUTE_LAMBDA = 2.0 / (ACUTE_DAYS + 1)
    const val CHRONIC_LAMBDA = 2.0 / (CHRONIC_DAYS + 1)

    /** Forme publiée seulement avec cet historique minimal (Gabbett 2016 : 4 semaines). */
    const val MIN_HISTORY_DAYS = 28L

    /** Et ce minimum de séances à charge connue sur la fenêtre de 42 jours. */
    const val MIN_KNOWN_SESSIONS = 5

    /** L'équilibre relatif n'est publié qu'au-delà (ratio trompeur à faible volume, Impellizzeri 2020). */
    const val MIN_CHRONIC_FOR_RELATIVE = 50.0

    /** Au-delà de cette fraîcheur, la dernière impulsion est éteinte (demi-vie ≈ 29 j). */
    const val STALE_DAYS = 28L

    data class Gap(val lengthDays: Long, val from: LocalDate, val until: LocalDate)

    fun evaluate(loads: Map<LocalDate, DayLoad>, dataDays: Set<LocalDate>, moment: PhysiologyMoment): LoadBalance {
        val yesterday = moment.day.minusDays(1)
        val countedDays = loads.values.filter { it.countedSessions > 0 }.map { it.day }.filter { !it.isAfter(yesterday) }
        if (countedDays.isEmpty()) {
            return LoadBalance(
                moment.day, null, null, null, null, null, Confidence.INSUFFICIENT,
                reasons = listOf("Charge inconnue : aucune séance réalisée dans le journal."),
                used = emptyList(),
                missing = listOf("Aucune séance réalisée dans le journal."),
            )
        }
        val first = countedDays.min()
        val last = countedDays.max()

        // EWMA au pas du jour, initialisée à la première impulsion connue (0 si ce
        // premier jour est lui-même inconnu : valeur neutre de départ, jour marqué).
        var acute = 0.0
        var chronic = 0.0
        var started = false
        var d = first
        while (!d.isAfter(yesterday)) {
            val impulse = loads[d]?.au ?: 0.0
            if (!started) {
                acute = impulse
                chronic = impulse
                started = true
            } else {
                acute = ACUTE_LAMBDA * impulse + (1 - ACUTE_LAMBDA) * acute
                chronic = CHRONIC_LAMBDA * impulse + (1 - CHRONIC_LAMBDA) * chronic
            }
            d = d.plusDays(1)
        }

        val windowStart = maxOf(first, yesterday.minusDays((CHRONIC_DAYS - 1).toLong()))
        val windowDays = windowStart.datesUntil(yesterday.plusDays(1)).toList()
        val knownSessions = windowDays.sumOf { day -> val v = loads[day]; if (v == null) 0 else v.countedSessions - v.unknownSessions }
        val unknownDays = windowDays.count { loads[it]?.unknownSessions ?: 0 > 0 }
        val historyDays = ChronoUnit.DAYS.between(first, yesterday) + 1
        val freshness = ChronoUnit.DAYS.between(last, yesterday)
        val gap = longestGap(windowStart, yesterday, dataDays)

        val missing = mutableListOf<String>()
        val reasons = mutableListOf<String>()
        val used = mutableListOf<String>()

        // — Ce qui est publié —
        val freshEnough = freshness <= STALE_DAYS
        var acuteKnown = freshEnough && knownSessions >= 1
        var chronicKnown = freshEnough && historyDays >= MIN_HISTORY_DAYS && knownSessions >= MIN_KNOWN_SESSIONS

        if (!freshEnough) missing.add("Pas de séance réalisée depuis ${French.accord(freshness.toInt(), "jour")}.")
        if (freshEnough && knownSessions < MIN_KNOWN_SESSIONS)
            missing.add("Seulement ${French.accord(knownSessions, "séance")} à charge connue sur $CHRONIC_DAYS jours (${MIN_KNOWN_SESSIONS} attendues pour un niveau habituel).")
        if (freshEnough && historyDays < MIN_HISTORY_DAYS)
            missing.add("Seulement ${French.accord(historyDays.toInt(), "jour")} d'historique ($MIN_HISTORY_DAYS attendus pour un niveau habituel).")

        // — Confiance (METHODES.md §5) —
        var level = if (knownSessions >= 12) ConfidenceLevel.HIGH
        else if (knownSessions >= MIN_KNOWN_SESSIONS) ConfidenceLevel.MEDIUM
        else ConfidenceLevel.LOW
        val confidenceReasons = mutableListOf<String>()
        if (historyDays < CHRONIC_DAYS) {
            confidenceReasons.add("Historique de ${French.accord(historyDays.toInt(), "jour")} seulement ($CHRONIC_DAYS attendus).")
            if (level < ConfidenceLevel.MEDIUM) level = ConfidenceLevel.MEDIUM
        }
        if (unknownDays > 0) {
            confidenceReasons.add("${French.accord(unknownDays, "jour")} avec séance à charge inconnue dans les $CHRONIC_DAYS jours.")
            level = lower(level)
        }
        if (gap != null && gap.lengthDays >= 7) {
            confidenceReasons.add("Trou de ${French.accord(gap.lengthDays.toInt(), "jour")} sans aucune donnée (du ${gap.from} au ${gap.until}).")
            level = lower(level)
        }
        when {
            freshness > STALE_DAYS -> level = ConfidenceLevel.INSUFFICIENT
            freshness >= 14 -> { confidenceReasons.add("Dernière séance il y a ${French.accord(freshness.toInt(), "jour")}."); level = lower(lower(level)) }
            freshness >= 4 -> { confidenceReasons.add("Dernière séance il y a ${French.accord(freshness.toInt(), "jour")}."); level = lower(level) }
        }
        // Une charge récente publiée sans niveau habituel reste au plus basse.
        if (!chronicKnown && acuteKnown && level < ConfidenceLevel.LOW) level = ConfidenceLevel.LOW
        if (level == ConfidenceLevel.INSUFFICIENT) {
            acuteKnown = false
            chronicKnown = false
        }

        if (acuteKnown) used.add("${French.accord(knownSessions, "séance")} à charge connue sur $CHRONIC_DAYS jours.")
        if (acuteKnown && chronicKnown) used.add("${French.accord(historyDays.toInt(), "jour")} d'historique de charge.")

        val publishedAcute = if (acuteKnown) acute else null
        val publishedChronic = if (chronicKnown) chronic else null
        val difference = if (publishedAcute != null && publishedChronic != null) publishedAcute - publishedChronic else null
        val relative = if (difference != null && publishedChronic!! > MIN_CHRONIC_FOR_RELATIVE) difference / publishedChronic else null

        if (publishedAcute != null && publishedChronic != null) {
            reasons.add("Ta charge récente (7 jours) : ${French.number(publishedAcute)} UA.")
            reasons.add("Ta charge habituelle (42 jours) : ${French.number(publishedChronic)} UA.")
            reasons.add(
                if (difference!! >= 0) "Équilibre : +${French.number(difference)} UA au-dessus de ton niveau habituel."
                else "Équilibre : ${French.number(difference)} UA sous ton niveau habituel.",
            )
            if (relative != null && relative != 0.0) {
                val percent = French.number(kotlin.math.abs(relative) * 100)
                reasons.add(
                    if (relative > 0) "Ta charge récente dépasse de $percent % ton niveau habituel."
                    else "Ta charge récente est inférieure de $percent % à ton niveau habituel.",
                )
            }
        } else if (publishedAcute != null) {
            reasons.add("Ta charge récente (7 jours) : ${French.number(publishedAcute)} UA.")
            reasons.add("Pas encore de niveau habituel : l'équilibre est inconnu.")
        } else {
            reasons.add("Charge inconnue : pas assez de données récentes.")
        }
        if (!freshEnough) reasons.add("Charge inconnue : pas de séance réalisée depuis ${French.accord(freshness.toInt(), "jour")}.")

        return LoadBalance(
            moment.day, last, publishedAcute, publishedChronic, difference, relative,
            Confidence(level, confidenceReasons), reasons, used, missing,
        )
    }

    private fun lower(level: ConfidenceLevel): ConfidenceLevel =
        ConfidenceLevel.entries[minOf(level.ordinal + 1, ConfidenceLevel.INSUFFICIENT.ordinal)]

    /** Plus longue suite de jours sans aucune donnée (ni séance ni mesure Santé) dans la fenêtre. */
    private fun longestGap(from: LocalDate, until: LocalDate, dataDays: Set<LocalDate>): Gap? {
        var best: Gap? = null
        var runStart: LocalDate? = null
        var d = from
        while (!d.isAfter(until)) {
            if (d in dataDays) {
                if (runStart != null) {
                    val len = ChronoUnit.DAYS.between(runStart, d.minusDays(1)) + 1
                    if (best == null || len > best!!.lengthDays) best = Gap(len, runStart, d.minusDays(1))
                    runStart = null
                }
            } else if (runStart == null) runStart = d
            d = d.plusDays(1)
        }
        if (runStart != null) {
            val len = ChronoUnit.DAYS.between(runStart, until) + 1
            if (best == null || len > best!!.lengthDays) best = Gap(len, runStart, until)
        }
        return best
    }
}
