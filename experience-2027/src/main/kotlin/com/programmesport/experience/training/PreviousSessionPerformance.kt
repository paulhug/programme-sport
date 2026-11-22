package com.programmesport.experience.training

import com.programmesport.Session
import com.programmesport.SetResult

/** The last observed session for each exercise before this session began. Read-only journal facts. */
data class PreviousSessionPerformance(val started: Long, val sets: List<SetResult>) {
    val last: SetResult get() = sets.last()

    companion object {
        fun of(sessions: List<Session>, current: Session, now: Long): Map<String, PreviousSessionPerformance> {
            val until = minOf(current.started, now)
            return sessions.asSequence()
                .filter { it.id != current.id && it.started <= until }
                .flatMap { past ->
                    past.actual.filter { it.at in past.started..until }
                        .groupBy { it.exercise }
                        .map { (exercise, sets) ->
                            // Ordinals restart at each step: warm-up set 3 is not after work set 1.
                            // Stable time ordering preserves the journal's order for equal timestamps.
                            exercise to PreviousSessionPerformance(past.started, sets.sortedBy { it.at })
                        }
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, readings) -> readings.maxWith(compareBy({ it.last.at }, { it.started })) }
        }
    }
}
