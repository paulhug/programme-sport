package com.programmesport.experience.training

import com.programmesport.*

/** A volatile utterance belongs to the exact observed source and clock, never to its ID alone. */
data class SessionGuidanceTicket(val source: Session, val issued: BenchmarkClock, val remainingMillis: Long?)

object SessionGuidanceAdmission {
    fun capture(source: Session, clock: BenchmarkClock): SessionGuidanceTicket =
        SessionGuidanceTicket(source, clock, (source.timer ?: source.workTimer)?.let { SessionTime.remaining(it, clock).millis })

    fun admits(ticket: SessionGuidanceTicket, current: Session?, clock: BenchmarkClock): Boolean {
        if (current == null || current != ticket.source || current.finished != null || !SessionTime.validClock(clock) ||
            clock.boot != ticket.issued.boot || clock.mono < ticket.issued.mono || clock.mono - ticket.issued.mono > 5_000) return false
        val timer = current.timer ?: current.workTimer ?: return true
        val remaining = SessionTime.remaining(timer, clock).millis
        return when {
            ticket.remainingMillis == null -> remaining == null
            ticket.remainingMillis == 0L -> remaining == 0L
            // Speech rounds remaining milliseconds up to a second. A queued number must still be true,
            // even when both readings are positive and the unchanged five-second lifetime is valid.
            else -> remaining != null && remaining > 0L &&
                1 + (remaining - 1) / 1000 == 1 + (ticket.remainingMillis - 1) / 1000
        }
    }

    /** The journal may already contain later actions by the time an asynchronous observer resumes. */
    fun actionIsCurrent(source: Session, actionId: String, current: Session?): Boolean =
        current == source && source.timelineActions.lastOrNull()?.id == actionId && actionId in source.actions
}
