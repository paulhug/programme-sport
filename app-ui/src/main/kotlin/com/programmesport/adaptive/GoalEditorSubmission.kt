package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Goal
import com.programmesport.GoalProgram
import java.util.UUID

internal typealias GoalEditorReceiptSave = (Goal?, GoalProgram?, Goal, (String) -> Unit, () -> Unit) -> Unit

/** Receipt identity is tied to one submission, not a name, a visible Goal ID or a callback composition. */
internal class GoalEditorSubmission {
    class Ticket(val source: Goal?, val parent: GoalProgram?, val value: Goal) {
        val id = UUID.randomUUID().toString()
        override fun toString() = "GoalEditorSubmission.Ticket(REDACTED)"
    }
    var pending by mutableStateOf<Ticket?>(null)
        private set
    var accepted by mutableStateOf<Ticket?>(null)
        private set
    var revision by mutableLongStateOf(0L)
        private set
    private var delivered: Ticket? = null
    fun begin(source: Goal?, parent: GoalProgram?, value: Goal): Ticket? {
        if (pending != null || accepted != null) return null
        require(source == null || source.id == value.id && source.created == value.created)
        return Ticket(source, parent, value).also { pending = it; revision++ }
    }
    fun fail(ticket: Ticket): Boolean {
        if (pending !== ticket) return false
        pending = null
        revision++
        return true
    }
    fun accept(ticket: Ticket) {
        if (pending === ticket) { pending = null; accepted = ticket; revision++ }
    }
    fun acknowledge(ticket: Ticket): Boolean {
        if (accepted !== ticket || delivered === ticket) return false
        delivered = ticket
        return true
    }
}

/** Wrap specialised creation forms without changing their existing draft or civil-time implementation. */
@Composable
internal fun GoalEditorWithReceipt(initial: Goal?, latest: Goal?, prefix: String, dismiss: () -> Unit,
    programs: List<GoalProgram>, ownerIdentity: String? = initial?.id,
    save: GoalEditorReceiptSave,
    onAccepted: ((Goal) -> Unit)? = null,
    content: @Composable (Goal?, () -> Unit, (Goal) -> Unit) -> Unit,
) = GoalEditorContinuityHost(initial, latest, prefix, dismiss, { _, _ -> }, ownerIdentity,
    programs = programs, saveWithReceipt = save, onAccepted = onAccepted, content = content)
