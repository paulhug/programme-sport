package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import com.programmesport.experience.outdoor.*

internal data class AtlasTrace(val metadata:OutingMetadata,val summary:RecordingSummary,val marks:List<OutingMark>)
internal object AtlasJourneyBinding {
    fun read(route:RunningRoute,primary:AtlasTrace?,reference:AtlasTrace?,now:Long,publication:AtlasRun.Publication?=null,onMap:Boolean=false):AtlasReading =
        AtlasJourneyReading.read(route,publication,primary?.summary,primary?.marks.orEmpty(),reference?.summary,reference?.marks.orEmpty(),now,
            primary?.metadata?.title,reference?.metadata?.title,primary?.metadata?.routeId,reference?.metadata?.routeId,onMap)
}
