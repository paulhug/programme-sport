package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

data class QualityEvent(
    val activity: Activity,
    val stimulus: Double,
    val fatigue: Double,
    val direct: Boolean,
)

data class QualityReview(
    val state: QualityState,
    val events: List<QualityEvent>,
    val goals: List<Goal>,
    val exercises: List<String>,
) {
    companion object {
        fun build(pack: Pack, input: Input, quality: String, now: Long): QualityReview {
            require(pack.qualities.any { it.id == quality })
            val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            val events =
                input.activities
                    .filter { it.at <= now }
                    .distinctBy { it.id }
                    .mapNotNull { activity ->
                        val c = engine.contribution(activity)
                        val stimulus = c.stimulus[quality] ?: 0.0
                        val fatigue = c.fatigue[quality] ?: 0.0
                        if (stimulus <= 0.0 && fatigue <= 0.0) null
                        else
                            QualityEvent(
                                activity,
                                stimulus,
                                fatigue,
                                quality in c.direct && stimulus >= .5,
                            )
                    }
                    .sortedWith(
                        compareBy<QualityEvent> { it.activity.at }.thenBy { it.activity.id }
                    )
            val exerciseIds =
                pack.exercises
                    .filter { (it.transfers[quality] ?: 0.0) > 0.0 || quality in it.direct }
                    .map { it.id }
                    .toSet()
            val realized =
                events
                    .flatMap { it.activity.sets }
                    .filter {
                        it.exercise in exerciseIds &&
                            it.at <= now &&
                            it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY)
                    }
                    .map { it.exercise }
                    .distinct()
                    .sorted()
            return QualityReview(
                engine.replay(input).getValue(quality),
                events,
                input.goals
                    .filter {
                        it.quality == quality &&
                            it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
                    }
                    .sortedBy { it.id },
                realized,
            )
        }
    }
}
