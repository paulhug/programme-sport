package com.programmesport.adaptive

import com.programmesport.experience.health.BackfillPhase
import java.time.LocalDate

/** One foreground synchronization: recent once, then each authorized missing window.
 * The caller must re-read consent and persist confirmation before asking for the next window.
 * Explicit "read older" stays a single-window action. No timers or background permission.
 */
internal class HealthBackfillPass {
    private val visited = mutableSetOf<Triple<BackfillPhase, LocalDate, LocalDate>>()

    fun phases(historyOnly: Boolean, quiet: Boolean): Sequence<BackfillPhase> = sequence {
        if (!historyOnly && !quiet) yield(BackfillPhase.RECENT)
        // Ten-year request limit, bounded even if a provider/planner returns one-day windows.
        repeat(if (historyOnly) 1 else 3660) { yield(BackfillPhase.HISTORY) }
    }

    fun accept(phase: BackfillPhase, from: LocalDate, until: LocalDate): Boolean =
        from < until && visited.add(Triple(phase, from, until))
}
