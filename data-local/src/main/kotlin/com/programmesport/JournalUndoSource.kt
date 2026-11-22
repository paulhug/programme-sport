package com.programmesport

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Volatile receipt provenance. Neither journal contents nor a durable restore token. */
internal class JournalUndoSource {
    class Lease internal constructor(internal val owner:JournalUndoSource,internal val epoch:Long) {
        internal val consumed=AtomicBoolean()
        override fun toString()="JournalUndoSourceLease(REDACTED)"
    }
    private val epoch=AtomicLong()
    fun capture()=Lease(this,epoch.get())
    fun accepts(lease:Lease)=lease.owner===this && lease.epoch==epoch.get() && !lease.consumed.get()
    fun invalidate() {epoch.incrementAndGet()}
    /** Caller holds the shared journal/Assistant commit boundary until after its TX. */
    fun consume(lease:Lease) {if(lease.owner===this)lease.consumed.set(true)}
}
