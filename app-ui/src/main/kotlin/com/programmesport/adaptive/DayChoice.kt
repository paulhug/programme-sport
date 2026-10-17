package com.programmesport.adaptive

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.Decision

/**
 * Repos du jour, tenu par une décision du journal.
 *
 * Ce n'est ni une activité, ni une performance, ni un report de séance à rattraper.
 * La décision la plus récente de la journée l'emporte. Une activité réellement observée
 * après ce choix rouvre les propositions : le repos ne survit pas à un entraînement fait.
 */
internal object DayChoice {
    const val DAY_MS = 86_400_000L
    const val REST_REASON =
        "Repos choisi aujourd’hui : aucune séance réalisée, aucun objectif modifié."
    const val RESUME_REASON =
        "Les propositions du jour sont de nouveau visibles. Aucune séance réalisée n’a été créée."

    fun declined(decisions: List<Decision>, activities: List<Activity>, now: Long): Boolean {
        val mark = decisions
            .asSequence()
            .filter { it.chosen == null && !it.applied && it.deferredPlan == null }
            .filter { now - it.at in 0 until DAY_MS }
            .filter { it.reasons.firstOrNull() == REST_REASON || it.reasons.firstOrNull() == RESUME_REASON }
            .maxByOrNull { it.at }
            ?: return false
        if (mark.reasons.firstOrNull() != REST_REASON) return false
        return activities.none { ActivityFacts.isObserved(it) && it.at > mark.at && it.at <= now }
    }
}
