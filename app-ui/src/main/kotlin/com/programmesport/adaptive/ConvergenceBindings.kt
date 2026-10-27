package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.timeline.*
import java.time.Instant
import java.time.ZoneId

/** The engine report is kept intact; the timeline only receives dated complementary proposals. */
internal object TrajectoryBinding {
    fun simulate(pack:Pack,snapshot:SportJournalSnapshot,now:Long,hypotheses:List<TrajectoryHypothesis>):SimulationReport =
        TrajectorySimulator.simulate(pack,SimulationRequest(UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements),hypotheses,now,14))

    fun projections(report:SimulationReport,arm:SimulationArm):List<TimelineProjection> {
        if(!arm.accepted)return emptyList()
        val zone=ZoneId.of(report.zoneId)
        return arm.planning?.proposals.orEmpty().mapNotNull { p ->
            val plan=p.proposal.plan ?: return@mapNotNull null
            val minutes=plan.estimatedMinutes.toDouble()
            TimelineProjection(Instant.ofEpochMilli(p.slot.startAt).atZone(zone).toLocalDate(),Lane.of(p.proposal.request.kind.sport),
                "Proposition conditionnelle · ${plan.plan.name}",minutes,minutes,
                "SportPlanner.plan sur copie · minutes proposées, pas une prédiction de performance ni un engagement")
        }
    }
}

/** No elevation resampling and no elevation source inferred from the routing provider. */
internal object AtlasEffortBinding {
    fun activity(route: RunningRoute, paceSecondsPerKm:Int?=null, speedKmh:Double?=null): AtlasActivity.Report =
        AtlasActivity.read(profile(route), AtlasActivity.Lens(route.travel,enteredPaceSecondsPerKm=paceSecondsPerKm,enteredSpeedKmh=speedKmh))
    fun profile(route:RunningRoute):AtlasSegmentEffort.Profile {
        val source=if(route.imported) route.source.takeIf {it.isNotBlank()} else null
        return AtlasSegmentEffort.ofRoute(route,provenance=source)
    }
}
