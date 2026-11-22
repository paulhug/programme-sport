package com.programmesport.adaptive

import androidx.compose.runtime.staticCompositionLocalOf

/** Root supplies live predicates, so a queued callback is rejected before the next Compose frame. */
internal val LocalAssistantInputEnabled = staticCompositionLocalOf<() -> Boolean> { { true } }
internal val LocalAssistantSurfaceActive = staticCompositionLocalOf<() -> Boolean> { { true } }
internal val LocalAssistantContextRequest = staticCompositionLocalOf<(() -> Long)?> { null }

/** Volatile input ownership. No draft, IME transcript or context is written to saved instance state. */
internal class AssistantInputOwnership {
    data class Owner(val conversation: String, val presentationEpoch: Long, val dataEpoch: Long,
        val contextRequest: Long, val handledRequest: Long, val context: String?, val lifecycleEpoch: Long,
        val request: Any?, val surfaceActive: Boolean, val policyEpoch: Int = 0) {
        override fun toString() = "AssistantInputOwner(REDACTED)"
    }
    class Ticket internal constructor(internal val owner: Owner) {
        override fun toString() = "AssistantInputTicket(REDACTED)"
    }
    private var active: Ticket? = null
    private var closed = false
    fun acquire(owner: Owner): Ticket {
        check(!closed)
        return active?.takeIf { it.owner == owner } ?: Ticket(owner).also { active = it }
    }
    fun current(ticket: Ticket, owner: Owner, allowed: Boolean): Boolean {
        if (closed || active !== ticket) return false
        if (!allowed || !owner.surfaceActive || ticket.owner != owner) { active = null; return false }
        return true
    }
    fun isOpen(): Boolean = !closed
    fun invalidate() { active = null }
    fun close() { active = null; closed = true }
}
