package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.*

internal data class AtlasTrace(val metadata:OutingMetadata,val summary:RecordingSummary,val marks:List<OutingMark>)
internal object AtlasJourneyBinding {
    fun read(route:RunningRoute,primary:AtlasTrace?,reference:AtlasTrace?,now:Long,publication:AtlasRun.Publication?=null):AtlasReading {
        val trace=primary?.takeIf {it.metadata.routeId==route.id}
        val ref=reference?.takeIf {it.metadata.routeId==route.id && it.metadata.id!=trace?.metadata?.id}
        val feed=AtlasRibbonFeed.of(route,null,publication,trace?.summary,trace?.marks.orEmpty(),ref?.summary,ref?.marks.orEmpty(),now)
        val r=feed.reading
        return AtlasReading(r.routeNameFr,r.routeM,FollowVerdict.valueOf(r.verdict.name),r.followedM,r.reversedM,r.activeSeconds,
            r.segments.map {RibbonSegment(it.id,it.fromM,it.toM,it.followedM,it.reversedM,it.activeSeconds,it.gradePercent,it.causesFr)},
            (r.notesFr+feed.missing+listOfNotNull(trace?.let {"Trace : ${it.metadata.title} · ${it.metadata.id}"})).distinct(),
            r.ghost?.let {GhostMark(GhostKind.valueOf(it.kind.name),it.atM,it.deltaSeconds,it.messageFr,it.referenceFr)})
    }
}
