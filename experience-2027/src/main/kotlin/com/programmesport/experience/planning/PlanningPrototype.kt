package com.programmesport.experience.planning

import java.time.Instant
import java.time.ZoneId

/**
 * Réducteur EN MÉMOIRE du prototype : applique une intention sur la liste d'engagements ([PlanningWrites], ce que Codex
 * persistera), puis repose les occurrences des seuls engagements touchés pour que l'agenda montre l'effet. Il ne
 * recalcule PAS les propositions ni les écarts : le prototype garde ceux du départ, et l'écran le dit (« Prototype :
 * écritures en mémoire »). En produit, Codex appelle `SportPlanner.plan` après chaque écriture et ce réducteur ne sert
 * pas. [PlanningIntent.Undo] se résout chez l'hôte, qui garde l'état d'avant.
 */
object PlanningPrototype {
    private const val DAY = 86_400_000L

    fun reduce(input: PlanningInput2027, intent: PlanningIntent): PlanningInput2027 {
        if (intent is PlanningIntent.Undo) return input
        val engagements = PlanningWrites.apply(input.engagements, intent)
        val touched = PlanningWrites.touched(intent)
        val kept = input.occurrences.filterNot { it.engagementId in touched }
        val fresh = engagements.filter { it.id in touched }.flatMap { layOut(it, input) }
        return input.copy(engagements = engagements, occurrences = (kept + fresh).sortedBy { it.startAt })
    }

    /**
     * Remplaçant de prototype pour l'étape 1 de `SportPlanner.plan` (occurrences d'UN engagement : jour ISO ou date
     * ponctuelle, validité, exceptions), aux mêmes conventions. Ni fenêtres, ni conflits, ni propositions.
     */
    internal fun layOut(e: Engagement2027, input: PlanningInput2027): List<Occurrence2027> {
        if (e.status != Engagement2027.Status.ACTIVE) return emptyList()
        val zone = ZoneId.of(input.zoneId)
        val eZone = ZoneId.of(e.zoneId)
        val today = Instant.ofEpochMilli(input.nowAt).atZone(zone).toLocalDate()
        return (0 until input.horizonDays).mapNotNull { offset ->
            val day = today.plusDays(offset.toLong())
            val dayStart = day.atStartOfDay(eZone).toInstant().toEpochMilli()
            val matches = when (e.recurrence) {
                Engagement2027.Recurrence.RECURRENT -> e.dayIso == day.dayOfWeek.value
                Engagement2027.Recurrence.ONE_OFF -> e.dayAt?.let { Instant.ofEpochMilli(it).atZone(eZone).toLocalDate() == day } == true
            }
            val valid = (e.fromAt == null || dayStart + DAY >= e.fromAt) && (e.untilAt == null || dayStart <= e.untilAt) && dayStart + DAY > input.nowAt
            if (!matches || !valid) return@mapNotNull null
            val same = e.exceptions.filter { Instant.ofEpochMilli(it.day).atZone(eZone).toLocalDate() == day }
            val moved = same.firstOrNull { it.kind == EngagementException2027.Kind.MOVED }?.let { m ->
                Occurrence2027(e.id, e.label, e.sport, (m.movedDay ?: dayStart) + (m.movedStartMinute ?: e.startMinute) * 60_000L, e.minutes)
            }
            Occurrence2027(e.id, e.label, e.sport, dayStart + e.startMinute * 60_000L, e.minutes,
                cancelled = same.any { it.kind == EngagementException2027.Kind.CANCELLED }, movedTo = moved)
        }
    }
}
