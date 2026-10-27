package com.programmesport

import java.time.Instant

/**
 * Prochain instant exclusif où un [SelfModel.read] peut différer, à données métier égales.
 * L'indice anatomique continu n'est pas une frontière : il est recalculé à part.
 * Minuit local couvre le jour civil, la semaine et les jours restants avant échéance.
 */
internal object SelfHorizon {
    private const val DAY = 86_400_000L
    private val FRESH = SelfCriteria.FRESH_DAYS * DAY

    fun exclusiveUntil(journal: SelfJournal, now: Long): Long {
        val zone = declaredZone(journal.input.settings).id
        val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        var until = midnight
        fun consider(at: Long?) {
            if (at != null && at > now && at < until) until = at
        }
        fun fresh(at: Long?) {
            if (at == null || at > now) return
            consider(at + FRESH)
        }
        journal.input.activities.forEach { activity ->
            consider(activity.at)
            fresh(activity.at)
            activity.sets.forEach { set ->
                consider(set.at)
                fresh(set.at)
            }
        }
        journal.tests.forEach {
            consider(it.at)
            fresh(it.at)
        }
        journal.observations.forEach {
            consider(it.at)
            fresh(it.at)
        }
        journal.input.pain.forEach { pain ->
            consider(pain.at)
            consider(pain.until)
            consider(pain.reviewAt)
            fresh(pain.at)
        }
        journal.input.goals.forEach { goal ->
            consider(goal.created)
            consider(goal.modified)
            consider(goal.deadline)
            consider(goal.baselineAt)
        }
        journal.input.sessions.forEach { session ->
            consider(session.started)
            consider(session.finished)
        }
        journal.input.decisions.forEach { decision ->
            consider(decision.at)
            consider(decision.at + DAY)
        }
        journal.engagements.forEach { engagement ->
            consider(engagement.dayAt)
            consider(engagement.fromAt)
            consider(engagement.untilAt)
            engagement.exceptions.forEach {
                consider(it.day)
                consider(it.movedDay)
            }
        }
        consider(journal.health.fromInclusive)
        consider(journal.health.untilExclusive)
        journal.entries.forEach { consider(it.recorded) }
        return if (until > now) until else now + 1
    }
}

/**
 * Recalcule seulement ce qui bouge avec l'instant à l'intérieur d'une fenêtre :
 * l'heure du rapport et l'indice logiciel. Si une zone franchit le seuil qui écarte
 * des propositions, le cache est refusé et le rapport est recalculé.
 */
internal object SelfInstant {
    fun refresh(pack: Pack, journal: SelfJournal, now: Long, held: MemorySlot): SelfReport? {
        val report = held.report
        val hasIndex = report.contracts.fatigue.any { it.softwareIndex != null } || report.contracts.regions.isNotEmpty()
        if (!hasIndex) return report.copy(at = now)
        val gate = HealthGate.gate(journal)
        val activities = SelfDedup.keep(gate.activities.filter { it.at <= now }).kept.map { it.copy(notes = null) }.sortedBy { it.id }
        val input = SelfCompute.filteredInput(journal, activities)
        val anatomy = AnatomicalLoad.review(pack, input, now)
        val hot = anatomy.zones.filter { it.score >= 1.0 }.map { it.zone }.toSet()
        if (hot != held.hotZones) return null
        val why = "Sollicitation tirée des séries du journal par AnatomicalLoad. physiologicalMeasurement reste absent : ce n'est pas une mesure physiologique. ${anatomy.limitations.firstOrNull().orEmpty()}"
        val regions = anatomy.zones.map { zone ->
            RegionContract(zone.zone, zone.evidence, null, zone.score, zone.status, why)
        }
        val declared = report.contracts.fatigue.filter { it.softwareIndex == null }
        val fatigue = anatomy.zones.map { zone ->
            FatigueReading(zone.zone, zone.score, null, emptyList(), EpistemicNature.DEDUCTION, "AnatomicalLoad")
        } + declared
        return report.copy(at = now, contracts = report.contracts.copy(regions = regions, fatigue = fatigue))
    }
}
