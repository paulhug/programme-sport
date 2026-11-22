package com.programmesport.adaptive

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.WeekActions
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** A canonical prescription, never a calculated proposal or a course occurrence. */
internal data class PlanningWorkoutRow(val expected: Activity, val date: LocalDate, val timeFr: String,
    val titleFr: String, val protectedReason: String?, val sourceZoneFr: String? = null)

internal object PlannedWorkoutPlanning {
    fun protectedReason(activity: Activity): String? = when {
        activity.state != ActivityState.PLANNED -> "Seule une séance encore prévue peut être déplacée."
        activity.sets.isNotEmpty() -> "Cette séance contient déjà des résultats. Ouvre sa source pour les consulter."
        activity.course != null -> "Ce créneau appartient à un engagement. Modifie le cours depuis sa fiche."
        activity.targets.isEmpty() -> "Cette activité ne porte pas de prescription de séance."
        else -> null
    }
    fun rows(activities: List<Activity>, zone: ZoneId): List<PlanningWorkoutRow> = activities
        .filter { it.state == ActivityState.PLANNED && it.course == null }
        .map { activity ->
            val local = Instant.ofEpochMilli(activity.at).atZone(zone)
            PlanningWorkoutRow(activity, local.toLocalDate(), local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                if (activity.targets.isNotEmpty()) WeekActions.adoptedPlan(activity).name else "Activité prévue",
                protectedReason(activity), activity.zone.takeIf { it != zone.id }?.let { "Horaire source : ${Instant.ofEpochMilli(activity.at).atZone(ZoneId.of(it))}" })
        }.sortedWith(compareBy({ it.expected.at }, { it.expected.id }))

    /** A day drop retains the source wall time, including seconds/milliseconds, in the displayed zone. */
    fun draft(source: Activity, date: LocalDate, zone: ZoneId): PlannedWorkoutMoveDraft {
        val local = Instant.ofEpochMilli(source.at).atZone(zone)
        return PlannedWorkoutMoveDraft(source, date.toString(), local.toLocalTime().toString(), zone.id)
    }
}

/** RAM only: the expected source is the exact value reviewed before a concurrent write. */
internal data class PlannedWorkoutMoveDraft(val expected: Activity, val dateText: String, val timeText: String,
    val zoneId: String, val offsetSeconds: Int? = null) {
    data class Check(val at: Long? = null, val error: String? = null, val offsets: List<ZoneOffset> = emptyList())
    fun check(now: Long): Check {
        PlannedWorkoutPlanning.protectedReason(expected)?.let { return Check(error = it) }
        val date = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT)) }.getOrNull()
            ?: return Check(error = "Indique une date complète : AAAA-MM-JJ.")
        val time = runCatching { LocalTime.parse(timeText.trim()) }.getOrNull()
            ?: return Check(error = "Indique une heure : HH:mm, avec secondes si nécessaire.")
        if (time.nano % 1_000_000 != 0) return Check(error = "La précision maximale est la milliseconde.")
        val zone = runCatching { ZoneId.of(zoneId) }.getOrNull() ?: return Check(error = "Ce fuseau n'est plus disponible.")
        val local = LocalDateTime.of(date, time)
        val offsets = zone.rules.getValidOffsets(local)
        if (offsets.isEmpty()) return Check(error = "Cette heure n'existe pas dans $zoneId lors du changement d'heure. Choisis une autre heure.")
        val offset = if (offsets.size == 1) offsets.single() else offsets.singleOrNull { it.totalSeconds == offsetSeconds }
            ?: return Check(error = "Cette heure existe deux fois. Choisis explicitement son décalage UTC.", offsets = offsets)
        val at = runCatching { local.toInstant(offset).toEpochMilli() }.getOrNull()
            ?: return Check(error = "Cette date dépasse les limites du journal.")
        if (at < now) return Check(error = "Choisis une heure à venir.", offsets = offsets.takeIf { it.size > 1 }.orEmpty())
        if (at == expected.at && zoneId == expected.zone) return Check(error = "Choisis une autre date ou heure.")
        return Check(at = at, offsets = offsets.takeIf { it.size > 1 }.orEmpty())
    }
}
