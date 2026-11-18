package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Read-only choices from the existing calendar engine. Nothing is selected or persisted here. */
object ActivityCourses {
    data class Choice(val ref: ActivityCourseRef, val labelFr: String) {
        val key get() = "${ref.engagementId}@${ref.occurrenceDay}"
    }
    fun key(ref: ActivityCourseRef) = "${ref.engagementId}@${ref.occurrenceDay}"

    fun choices(pack: Pack, input: Input, engagements: List<SportEngagement>, sport: String, at: Long,
                existing: ActivityCourseRef? = null): List<Choice> {
        val zone = ZoneId.of(input.settings.timeZoneId ?: ZoneId.systemDefault().id)
        val start = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().minusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val plan = SportPlanner.plan(pack, input, engagements, start, horizonDays = 5, commitmentsOnly = true)
        val format = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.FRENCH)
        val choices = plan.occurrences.mapNotNull { occurrence ->
            if (occurrence.cancelled || occurrence.sport != sport) return@mapNotNull null
            val course = engagements.firstOrNull { it.id == occurrence.engagementId } ?: return@mapNotNull null
            val local = ZoneId.of(course.zoneId)
            val effective = occurrence.movedTo ?: occurrence
            val date = Instant.ofEpochMilli(at).atZone(local).toLocalDate()
            val from = Instant.ofEpochMilli(effective.startAt).atZone(local)
            val until = Instant.ofEpochMilli(effective.startAt + effective.minutes * 60_000L - 1).atZone(local).toLocalDate()
            if (date !in from.toLocalDate()..until) return@mapNotNull null
            val original = Instant.ofEpochMilli(occurrence.startAt).atZone(local).toLocalDate()
            val ref = ActivityCourseRef(course.id, original.atStartOfDay(local).toInstant().toEpochMilli())
            Choice(ref, "${course.label} · ${format.format(from)} · ${effective.minutes} min" +
                if (occurrence.movedTo != null) " (prévu le $original)" else "")
        }.distinctBy { it.ref }.toMutableList()
        // A course can have ended since its realization. Keeping the existing declaration is not a new confirmation.
        if (existing != null && choices.none { it.ref == existing }) {
            val label = engagements.firstOrNull { it.id == existing.engagementId }?.label ?: "Cours conservé dans le journal"
            choices += Choice(existing, "$label · association déjà confirmée")
        }
        return choices
    }
}
