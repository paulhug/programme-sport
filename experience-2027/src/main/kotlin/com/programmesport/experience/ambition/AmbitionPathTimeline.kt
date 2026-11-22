package com.programmesport.experience.ambition

import com.programmesport.experience.timeline.*
import java.time.Instant

/** Documentary navigation only: path decisions never enter sporting events or their aggregates. */
object AmbitionPathTimeline {
    fun scene(input: TimelineInput, scale: TimeScale, decisions: List<AmbitionPathDecisionScene>,
        sportEvents: List<TimelineEvent> = LifeTimeline.events(input)): LifeTimelineScene {
        val origin = decisions.asSequence().filter { it.at in 0..input.nowAt && it.eventRevision.isNotBlank() }
            .filter { Instant.ofEpochMilli(it.at).atZone(input.zone).toLocalDate() == it.day }
            .minOfOrNull { it.day }
        return LifeTimeline.scene(input, scale, sportEvents, documentaryOrigin = origin)
    }
}
