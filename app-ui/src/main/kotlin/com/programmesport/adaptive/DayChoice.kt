package com.programmesport.adaptive

import com.programmesport.Activity
import com.programmesport.Decision
import com.programmesport.DayRestDecision
import java.time.ZoneId

/**
 * Repos du jour, tenu par une décision du journal.
 *
 * Ce n'est ni une activité, ni une performance, ni un report de séance à rattraper.
 * La décision la plus récente de la journée l'emporte. Une activité réellement observée
 * après ce choix rouvre les propositions : le repos ne survit pas à un entraînement fait.
 */
internal object DayChoice {
    const val DAY_MS = 86_400_000L
    const val REST_REASON = DayRestDecision.REST_REASON
    const val RESUME_REASON = DayRestDecision.RESUME_REASON

    fun declined(decisions: List<Decision>, activities: List<Activity>, now: Long,
        zone: ZoneId = ZoneId.systemDefault()): Boolean = DayRestDecision.declined(decisions, activities, now, zone)
}
