package com.programmesport.adaptive

/** Cross-thread invalidation, delivery on the single Android UI owner. No queued cue survives pause/stop. */
internal class GuidanceOutputGeneration {
    internal class Ticket internal constructor(val sequence: Long, val disconnect: Boolean)
    @Volatile private var current = Ticket(0, false)
    @Volatile private var applied = current
    fun capture(): Ticket = current

    @Synchronized fun invalidate(disconnect: Boolean): Ticket {
        // An unapplied terminal stop must not be lost behind a later pause.
        current = Ticket(current.sequence + 1, disconnect || current !== applied && current.disconnect)
        return current
    }

    /** Must run on the UI owner, including stop callbacks. A newer valid cue may arrive before queued cleanup. */
    fun deliver(ticket: Ticket, stop: (Boolean) -> Unit, output: () -> Unit = {}) {
        if (ticket !== current) return
        if (applied !== ticket) {
            stop(ticket.disconnect)
            applied = ticket
        }
        if (ticket === current) output()
    }
}
