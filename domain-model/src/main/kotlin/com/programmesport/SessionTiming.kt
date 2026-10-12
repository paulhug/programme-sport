package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
enum class SessionClockIssue {
    LEGACY_NO_ORIGIN, UNKNOWN_ORIGIN, ORIGIN_CHANGED, MONOTONIC_REGRESSION, INVALID_CLOCK,
}

/** Optional for old journals. Milliseconds are measured, not civil-clock estimates. */
@Serializable
data class SessionTiming(
    val anchor: BenchmarkClock,
    val byStageMillis: Map<Stage, Long> = emptyMap(),
    val issue: SessionClockIssue? = null,
    val schema: Int = 1,
)

data class SessionTimerReading(val seconds: Int?, val issue: SessionClockIssue? = null, val millis: Long? = seconds?.toLong()?.times(1000))
data class SessionDurationReading(
    val measuredMillis: Long,
    val byStageMillis: Map<Stage, Long>,
    val issue: SessionClockIssue?,
) {
    val exactMillis: Long? get() = measuredMillis.takeIf { issue == null }
}
