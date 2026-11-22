package com.programmesport.adaptive

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One lifecycle for every local caller, including narration and prewarming. No persisted state. */
internal class LocalInferenceWorkOwner(private val scope: CoroutineScope,
    private val idleMillis: Long = 5 * 60_000L, private val release: () -> Unit) {
    class Ticket internal constructor(internal val epoch: Long, internal val sequence: Long)
    private val gate = Any()
    private var epoch = 0L
    private var sequence = 0L
    private val active = mutableSetOf<Ticket>()
    private var idle: Job? = null

    fun generation():Long = synchronized(gate) {epoch}

    fun ifGeneration(expected:Long,block:()->Unit) = synchronized(gate) {
        if(expected==epoch)block()
    }

    fun begin(expectedGeneration:Long?=null): Ticket = synchronized(gate) {
        if(expectedGeneration!=null && expectedGeneration!=epoch)throw CancellationException("Local inference retired")
        idle?.cancel(); idle = null
        Ticket(epoch, ++sequence).also { active += it }
    }

    fun isCurrent(ticket: Ticket): Boolean = synchronized(gate) { ticket.epoch == epoch && ticket in active }
    fun isLatest(ticket: Ticket): Boolean = synchronized(gate) { ticket.epoch == epoch && ticket.sequence == sequence && ticket in active }

    /** Tiny synchronous registration steps share the release boundary, never a suspending JNI call. */
    fun <T> current(ticket: Ticket, block: () -> T): T = synchronized(gate) {
        if (ticket.epoch != epoch || ticket !in active) throw CancellationException("Local inference retired")
        block()
    }

    fun requireCurrent(ticket: Ticket) = current(ticket) { Unit }

    fun finish(ticket: Ticket) = synchronized(gate) {
        if (!active.remove(ticket) || ticket.epoch != epoch || active.isNotEmpty()) return@synchronized
        val expected = epoch
        val expectedSequence = sequence
        idle?.cancel()
        idle = scope.launch {
            delay(idleMillis)
            synchronized(gate) {
                if (expected == epoch && expectedSequence == sequence && active.isEmpty()) release()
            }
        }
    }

    /** New work cannot register between retiring tickets and detaching the old transport. */
    fun retire(action: () -> Unit) = synchronized(gate) {
        epoch++
        idle?.cancel(); idle = null
        active.clear()
        action()
    }
}
