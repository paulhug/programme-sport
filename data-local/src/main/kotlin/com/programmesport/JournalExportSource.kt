package com.programmesport

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Volatile source fence for explicit exports, including a targeted privacy erasure. */
internal class JournalExportSource {
    class Lease internal constructor(internal val owner:JournalExportSource,internal val epoch:Long) {
        override fun toString()="JournalExportSourceLease(REDACTED)"
    }
    private val mutableRevision=MutableStateFlow(0L)
    val revision=mutableRevision.asStateFlow()
    private var changing=false
    @Synchronized fun capture()=Lease(this,mutableRevision.value)
    @Synchronized fun current(lease:Lease)=!changing && lease.owner===this && lease.epoch==mutableRevision.value
    @Synchronized fun beginChange() {changing=true;mutableRevision.value++}
    @Synchronized fun endChange() {changing=false;mutableRevision.value++}
}
