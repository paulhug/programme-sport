package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.LocalDate

/**
 * Charge d'une séance : inconnue (`au` null) si une donnée manque — jamais devinée
 * (METHODES.md §1). `counted` distingue une séance réalisée (charge connue ou
 * inconnue) d'une séance non réalisée (annulée, planifiée…) : seule une séance
 * réalisée ouvre un jour dans le journal de charge.
 */
data class SessionLoad(
    val sessionId: String,
    val day: LocalDate,
    val au: Double?,
    val counted: Boolean,
    val discarded: Boolean,
    val reasons: List<String>,
)

/**
 * Charge d'une journée. `au` null = au moins une séance réalisée mais aucune charge
 * connue ce jour-là : le jour est inconnu, il n'est pas un jour de repos.
 */
data class DayLoad(
    val day: LocalDate,
    val au: Double?,
    val countedSessions: Int,
    val unknownSessions: Int,
    val discardedSessions: Int,
    val sessions: List<SessionLoad>,
)

/**
 * Charge interne sRPE (Foster et al. 2001) : durée (minutes) × effort ressenti
 * (RPE 0–10), en unités arbitraires (UA). Une donnée absente ou impossible n'est
 * jamais remplacée : la charge est inconnue et la raison le dit.
 */
object TrainingLoad {
    const val MIN_RPE = 0.0
    const val MAX_RPE = 10.0
    const val MIN_DURATION_SECONDS = 1L
    const val MAX_DURATION_SECONDS = 24L * 3600L

    /** Séances réalisées : terminées ou partielles (QUESTIONS.md n° 4). */
    val COUNTED_STATES: Set<ActivityState> = setOf(ActivityState.COMPLETED, ActivityState.PARTIAL)

    private fun notRealizedLabel(status: ActivityState): String = when (status) {
        ActivityState.PLANNED -> "planifiée"
        ActivityState.PROPOSED -> "proposée"
        ActivityState.STARTED -> "en cours"
        ActivityState.ABANDONED -> "abandonnée"
        ActivityState.CANCELLED -> "annulée"
        else -> "non réalisée"
    }

    fun sessionLoad(session: SessionLogInput): SessionLoad {
        if (session.status !in COUNTED_STATES) {
            return SessionLoad(
                session.id, session.day, null, counted = false, discarded = false,
                reasons = listOf("Séance ${notRealizedLabel(session.status)} : pas de charge d'entraînement."),
            )
        }
        val rpe = session.rpe
        if (rpe == null) {
            return unknown(session, "Charge inconnue : l'effort ressenti n'est pas renseigné.")
        }
        if (!rpe.isFinite() || rpe < MIN_RPE || rpe > MAX_RPE) {
            return SessionLoad(
                session.id, session.day, null, counted = true, discarded = true,
                reasons = listOf("Effort ressenti à ${French.number(rpe)} sur 10 : valeur impossible, écartée."),
            )
        }
        val duration = session.durationSeconds
        if (duration == null) {
            return unknown(session, "Charge inconnue : la durée n'est pas renseignée.")
        }
        if (duration < MIN_DURATION_SECONDS || duration > MAX_DURATION_SECONDS) {
            return SessionLoad(
                session.id, session.day, null, counted = true, discarded = true,
                reasons = listOf("Durée annoncée (${French.hoursMinutes(duration)}) : valeur impossible, écartée."),
            )
        }
        val au = duration / 60.0 * rpe
        return SessionLoad(
            session.id, session.day, au, counted = true, discarded = false,
            reasons = listOf(
                "Charge de la séance : ${French.hoursMinutes(duration)} à l'effort ${French.number(rpe)} → ${French.number(au)} UA (durée × effort ressenti).",
            ),
        )
    }

    private fun unknown(session: SessionLogInput, reason: String) =
        SessionLoad(session.id, session.day, null, counted = true, discarded = false, reasons = listOf(reason))

    /**
     * Charges par jour civil, triées. Les jours sans séance réalisée sont absents de la
     * carte : pour l'EWMA, un jour absent est un jour de charge 0 (hypothèse du journal
     * complet) ; un jour présent à `au` null est un jour inconnu (METHODES.md §2).
     */
    fun dailyLoads(sessions: List<SessionLogInput>): Map<LocalDate, DayLoad> {
        val byDay = sessions.groupBy { it.day }.toSortedMap()
        val out = LinkedHashMap<LocalDate, DayLoad>()
        for ((day, daySessions) in byDay) {
            val loads = daySessions.map(::sessionLoad).sortedBy { it.sessionId }
            val counted = loads.filter { it.counted }
            // Seule une séance réalisée ouvre un jour : un jour de séances annulées
            // reste un jour de charge 0 (repos au sens du journal), jamais « inconnu ».
            if (counted.isEmpty()) continue
            val known = counted.filter { it.au != null }
            out[day] = DayLoad(
                day = day,
                au = if (known.isEmpty()) null else known.sumOf { it.au!! },
                countedSessions = counted.size,
                unknownSessions = counted.count { it.au == null },
                discardedSessions = counted.count { it.discarded },
                sessions = loads,
            )
        }
        return out
    }
}
