package com.programmesport

/** A read-only recovery review in RAM, never a durable permit or a replacement session. */
data class SessionRecoveryState(val source: Session, val duration: SessionDurationReading,
    val rest: SessionTimerReading?, val work: SessionTimerReading?, val actions: Set<ActionKind>) {
    val needed: Boolean get() = source.finished == null &&
        (duration.issue != null || rest?.issue != null || work?.issue != null)
}

object SessionRecovery {
    private fun probe(source: Session, kind: ActionKind, clock: BenchmarkClock): Boolean = runCatching {
        var suffix = 1
        while ("recovery-preview-$suffix" in source.actions) suffix++
        val next = SessionReducer.apply(source, Action("recovery-preview-$suffix", source.id, kind,
            clock.wall, clock.mono, clock.boot))
        require(next.actual == source.actual && next.plan == source.plan && next.done == source.done &&
            next.skipped == source.skipped && next.pending == source.pending && next.retired == source.retired)
        require(listOfNotNull(next.timer, next.workTimer).all(SessionTime::valid))
    }.isSuccess

    fun inspect(source: Session, clock: BenchmarkClock): SessionRecoveryState {
        val duration = SessionTime.reading(source, clock)
        val rest = source.timer?.let { SessionTime.remaining(it, clock) }
        val work = source.workTimer?.let { SessionTime.remaining(it, clock) }
        val needed = source.finished == null && (duration.issue != null || rest?.issue != null || work?.issue != null)
        val candidates = if (!needed) emptySet() else buildSet {
            if (source.stage == Stage.PAUSED) add(ActionKind.RESUME) else add(ActionKind.PAUSE)
            if (source.stage == Stage.REST && rest?.issue != null) add(ActionKind.READY)
            if (source.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) && work?.issue != null) add(ActionKind.RESET_TIMER)
            add(ActionKind.ABORT)
        }
        return SessionRecoveryState(source, duration, rest, work, candidates.filter { probe(source, it, clock) }.toSet())
    }

    /** A new session revision or a different clock diagnosis requires a freshly rendered choice. */
    fun accepts(review: SessionRecoveryState, current: Session, kind: ActionKind, clock: BenchmarkClock): Boolean {
        if (current != review.source || !SessionTime.validClock(clock)) return false
        val fresh = runCatching { inspect(current, clock) }.getOrNull() ?: return false
        return kind in review.actions && kind in fresh.actions && fresh.duration.issue == review.duration.issue &&
            fresh.rest?.issue == review.rest?.issue && fresh.work?.issue == review.work?.issue
    }
}
