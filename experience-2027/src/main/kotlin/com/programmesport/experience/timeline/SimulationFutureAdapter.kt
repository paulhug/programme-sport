package com.programmesport.experience.timeline

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Mechanical presentation adapter. No persistence, adoption or invented scheduling. */
object SimulationFutureAdapter {
    fun read(report: SimulationReport, facts: UserTrajectoryFacts, displayedAt: Long = report.now): List<FutureArm> =
        (listOf(report.baseline) + report.arms).map { arm ->
            read(arm, TrajectoryTimeline.read(arm, facts, ZoneId.of(report.zoneId), report.horizonDays), displayedAt)
        }

    fun read(arm: SimulationArm, timeline: SimulationTimeline, now: Long): FutureArm {
        require(timeline.hypothesisId == arm.hypothesisId) { "Timeline belongs to another hypothesis" }
        val zone = ZoneId.of(timeline.zoneId)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val refused = arm.refusedFr
        val dated = if (refused != null) emptyList() else timeline.items.mapNotNull { item -> seanceDatee(item, today) }
        val conditional = if (refused != null) emptyList() else {
            check(timeline.items.filter { it.kind == FilItemKind.CONDITIONAL_PROPOSAL }.all { it.day == null && it.at == null })
            arm.conditionalPairs()
        }
        return FutureArm(
            id = arm.hypothesisId,
            labelFr = arm.label,
            calendarFr = arm.calendarPhraseFr,
            dated = dated,
            conditional = conditional,
            goalsFr = if (refused != null) emptyList() else arm.goalsFr(),
            refusedFr = refused,
            provenanceFr = arm.provenance.lineFr,
            calendarGapFr = arm.calendarGapFr,
        )
    }

    private fun seanceDatee(item: FilItem, today: LocalDate): TimelineEvent? {
        if (!item.ghostOnFil) return null
        if (item.kind != FilItemKind.DATED_ENGAGEMENT && item.kind != FilItemKind.DATED_COMPLEMENTARY) return null
        val at = checkNotNull(item.at) { "Instant manquant pour ${item.id}" }
        val day = checkNotNull(item.day) { "Jour manquant pour ${item.id}" }
        val minutes = checkNotNull(item.low?.takeIf { item.unit == "min" }) { "Minutes manquantes pour ${item.id}" }
        val nature = when (item.kind) {
            FilItemKind.DATED_ENGAGEMENT -> Nature.PLANNED
            FilItemKind.DATED_COMPLEMENTARY -> Nature.PROPOSED
            else -> return null
        }
        val ref = when (nature) {
            Nature.PLANNED -> TimelineRef.PlannedRef(checkNotNull(item.engagementId))
            Nature.PROPOSED -> TimelineRef.ProposalRef(item.planId, startable = day == today)
            else -> return null
        }
        return TimelineEvent(
            id = item.id,
            nature = nature,
            at = at,
            day = day,
            lane = Lane.of(item.sport),
            titleFr = item.labelFr,
            detailFr = item.methodFr,
            sourceFr = item.origin,
            ref = ref,
            seconds = (minutes * 60).toLong(),
            distanceM = null,
            caveatFr = if (item.standing == ValueStanding.ESTIMATE) item.limitsFr else null,
        )
    }

}
