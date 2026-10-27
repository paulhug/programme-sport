package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.*

internal data class AtlasTrace(val metadata:OutingMetadata,val summary:RecordingSummary,val marks:List<OutingMark>)
internal object AtlasJourneyBinding {
    fun read(route:RunningRoute,primary:AtlasTrace?,reference:AtlasTrace?,now:Long):AtlasReading {
        val profile=AtlasEffortBinding.profile(route)
        val trace=primary?.takeIf {it.metadata.routeId==route.id}
        if(trace==null) return AtlasReading(route.name,profile.distanceM,FollowVerdict.INSUFFICIENT,0.0,0.0,null,
            profile.segments.map {RibbonSegment("${route.id}:${it.index}",it.fromM,it.toM,0.0,0.0,null,null,listOf("Aucune trace liée à cet itinéraire."))},
            listOf("Géométrie : ${route.source}. Aucun passage prouvé sans trace canonique liée."),null)
        val report=AtlasFollow.compare(route.points,trace.summary,trace.marks,profile.segments,route.id)
        val ref=reference?.takeIf {it.metadata.routeId==route.id && it.metadata.id!=trace.metadata.id}
        val ghost=ref?.let {AtlasGhost.frame(trace.summary,trace.marks,it.summary,it.marks,now)}
        return AtlasReading(route.name,report.routeM,FollowVerdict.valueOf(report.verdict.name),report.followedM,report.reversedM,
            report.activeSeconds,report.segments.map {RibbonSegment(it.segmentId,it.fromM,it.toM,it.followedM,it.reversedM,
                it.activeSeconds,it.gradePercent,if(it.causes.isEmpty())emptyList() else listOf(it.becauseFr))},
            report.notes+listOf("Trace : ${trace.metadata.title} · ${trace.metadata.id}")+report.doubts.map {it.becauseFr},
            ghost?.let {GhostMark(GhostKind.valueOf(it.kind.name),it.atDistanceM,it.deltaSeconds,it.messageFr,"${ref!!.metadata.title} · ${it.referenceId}")})
    }
}
