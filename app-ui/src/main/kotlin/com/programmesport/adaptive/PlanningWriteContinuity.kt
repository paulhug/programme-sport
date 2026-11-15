package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.util.UUID

/** The VM's completion mutates this RAM holder, never a departed composition's primitive state. */
internal class PlanningWriteContinuity {
    class Ticket(val owner: Long, val draft: EngagementDraft, val move: MoveDraft, val selection: String?,
                 /** Revision shown when the write was confirmed; its receipt waits until the screen has left it. */
                 val baseRevision: List<String>? = null) {
        val id = UUID.randomUUID().toString()
        var writtenRevision: List<String>? = null
            internal set
        override fun toString() = "PlanningWriteContinuity.Ticket(REDACTED)"
    }
    val receipt = mutableStateOf<String?>(null)
    val undoBefore = mutableStateOf<List<SportEngagement>?>(null)
    val undoAfter = mutableStateOf<List<SportEngagement>?>(null)
    val error = mutableStateOf<String?>(null)
    var pending by mutableStateOf<Ticket?>(null)
        private set
    var completed by mutableStateOf<Ticket?>(null)
        private set
    fun begin(owner: Long, draft: EngagementDraft, move: MoveDraft, selection: String?, baseRevision: List<String>? = null): Ticket? {
        if (pending != null || completed != null) return null
        return Ticket(owner, draft, move, selection, baseRevision?.toList()).also { pending = it; error.value = null }
    }
    /** The form currently on screen; a late refusal of an earlier form never lands in a newer draft. */
    var currentOwner: Long = 0L
    fun fail(ticket: Ticket, reason: String, late: (String) -> Unit = {}) {
        if (pending !== ticket) return
        pending = null
        if (ticket.owner == currentOwner) error.value = reason else late(reason)
    }
    fun accepted(ticket: Ticket, text: String, before: List<SportEngagement>?, after: List<SportEngagement>?, revision: List<String>) {
        if (pending !== ticket) return
        receipt.value = text; undoBefore.value = before; undoAfter.value = after
        ticket.writtenRevision = revision.toList()
        pending = null; completed = ticket
    }
    fun consumed(ticket: Ticket) { if (completed === ticket) completed = null }
}

/** Keeps a target until the existing global P4 review has actually been published. */
internal class PlanningWorkoutReviewContinuity {
    class Ticket(val owner: Long, val draft: PlannedWorkoutMoveDraft) {
        val id = UUID.randomUUID().toString()
        override fun toString() = "PlanningWorkoutReviewContinuity.Ticket(REDACTED)"
    }
    val error = mutableStateOf<String?>(null)
    var pending by mutableStateOf<Ticket?>(null)
        private set
    var ready by mutableStateOf<Ticket?>(null)
        private set
    fun begin(owner: Long, draft: PlannedWorkoutMoveDraft): Ticket? {
        if (pending != null || ready != null) return null
        return Ticket(owner, draft).also { pending = it; error.value = null }
    }
    fun fail(ticket: Ticket, reason: String) { if (pending === ticket) { pending = null; error.value = reason } }
    fun prepared(ticket: Ticket) { if (pending === ticket) { pending = null; ready = ticket } }
    fun consumed(ticket: Ticket) { if (ready === ticket) ready = null }
}

/** Only the existing VM success callback produces a return receipt. Refusal never blocks a retry. */
internal class PlanningSessionStartContinuity {
    class Ticket(val owner: Long, val selection: String?) {
        val id = UUID.randomUUID().toString()
        var delivered = false
            internal set
        override fun toString() = "PlanningSessionStartContinuity.Ticket(REDACTED)"
    }
    private var requested: Ticket? = null
    var completed by mutableStateOf<Ticket?>(null)
        private set
    fun begin(owner: Long, selection: String?) = Ticket(owner, selection).also { requested = it }
    fun accepted(ticket: Ticket) {
        if (requested === ticket && !ticket.delivered) { ticket.delivered = true; completed = ticket }
    }
    fun consume(owner: Long, selection: String?): Boolean {
        val receipt = completed ?: return false
        completed = null
        return receipt.owner == owner && receipt.selection == selection
    }
}
