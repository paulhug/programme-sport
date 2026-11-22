package com.programmesport

import java.time.Instant
import java.time.ZoneId

/** Existing journal markers shared by presentation and reviewed Assistant actions. */
object DayRestDecision {
    const val REST_REASON = "Repos choisi aujourd’hui : aucune séance réalisée, aucun objectif modifié."
    const val RESUME_REASON = "Les propositions du jour sont de nouveau visibles. Aucune séance réalisée n’a été créée."

    fun rest(id: String, at: Long) = Decision(id, at, null, listOf(REST_REASON))

    fun declined(decisions: List<Decision>, activities: List<Activity>, now: Long, zone: ZoneId): Boolean {
        val start = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val latest = decisions.asSequence()
            .filter { it.chosen == null && !it.applied && it.deferredPlan == null && it.at in start..now }
            .filter { it.reasons.firstOrNull() in setOf(REST_REASON, RESUME_REASON) }
            .maxByOrNull { it.at } ?: return false
        return latest.reasons.firstOrNull() == REST_REASON &&
            activities.none { ActivityFacts.isObserved(it) && it.at > latest.at && it.at <= now }
    }
}
