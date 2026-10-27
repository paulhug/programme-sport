package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.timeline.*

/** The engine report is kept intact; SimulationFutureAdapter owns the official timeline projection. */
internal object TrajectoryBinding {
    fun simulate(pack:Pack,snapshot:SportJournalSnapshot,now:Long,hypotheses:List<TrajectoryHypothesis>,horizonDays:Int=14):SimulationReport =
        TrajectorySimulator.simulate(pack,SimulationRequest(UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements),hypotheses,now,horizonDays))


}

/** No elevation resampling and no elevation source inferred from the routing provider. */
internal object AtlasEffortBinding {
    fun activity(route: RunningRoute, paceSecondsPerKm:Int?=null, speedKmh:Double?=null): AtlasActivity.Report =
        AtlasActivity.read(profile(route), AtlasActivity.Lens(route.travel,
            outdoor=when(route.travel) {
                TravelMode.RUN -> if(route.mode==RunMode.TRAIL) com.programmesport.outing.OutdoorKind.TRAIL else com.programmesport.outing.OutdoorKind.RUN
                TravelMode.WALK -> com.programmesport.outing.OutdoorKind.WALK
                TravelMode.BIKE -> com.programmesport.outing.OutdoorKind.BIKE
            },enteredPaceSecondsPerKm=paceSecondsPerKm,enteredSpeedKmh=speedKmh))
    fun profile(route:RunningRoute):AtlasSegmentEffort.Profile {
        val source=if(route.imported) route.source.takeIf {it.isNotBlank()} else null
        return AtlasSegmentEffort.ofRoute(route,provenance=source)
    }
}
