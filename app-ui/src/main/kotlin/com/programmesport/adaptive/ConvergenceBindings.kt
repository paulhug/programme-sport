package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.timeline.*

/** The engine report is kept intact; SimulationFutureAdapter owns the official timeline projection. */
internal object TrajectoryBinding {
    fun facts(snapshot:SportJournalSnapshot):UserTrajectoryFacts = UserTrajectoryFacts(
        snapshot.input.copy(settings=snapshot.input.settings.copy(timeZoneId=snapshot.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)),
        snapshot.tests,snapshot.engagements,plannedActivities=snapshot.plannedActivities)

    fun simulate(pack:Pack,snapshot:SportJournalSnapshot,now:Long,hypotheses:List<TrajectoryHypothesis>,horizonDays:Int=14):SimulationReport =
        TrajectorySimulator.simulate(pack,SimulationRequest(facts(snapshot),hypotheses,now,horizonDays))


}

/** No elevation resampling and no elevation source inferred from the routing provider. */
internal object AtlasEffortBinding {
    fun activity(route: RunningRoute, paceSecondsPerKm:Int?=null, speedKmh:Double?=null, elevationSource:String?=null): AtlasActivity.Report =
        AtlasActivity.read(profile(route,elevationSource), AtlasActivity.Lens(route.travel,
            outdoor=when(route.travel) {
                TravelMode.RUN -> if(route.mode==RunMode.TRAIL) com.programmesport.outing.OutdoorKind.TRAIL else com.programmesport.outing.OutdoorKind.RUN
                TravelMode.WALK -> com.programmesport.outing.OutdoorKind.WALK
                TravelMode.BIKE -> com.programmesport.outing.OutdoorKind.BIKE
            },enteredPaceSecondsPerKm=paceSecondsPerKm,enteredSpeedKmh=speedKmh))
    fun profile(route:RunningRoute,elevationSource:String?=null):AtlasSegmentEffort.Profile {
        val phrase=AtlasRun.reliefPhrase(route,elevationSource)?.takeIf {AtlasProvenance.establishes(it)}
        return AtlasSegmentEffort.ofRoute(route,provenance=phrase)
    }
}
