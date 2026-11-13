package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.ActionDraft
import com.programmesport.JournalUndo
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** RAM authorization for a rendered gesture, never a transaction permit or saved unlock state. */
internal class JournalGestureAuthority(private val generation:()->Long,private val allowed:()->Boolean,
    private val sourceGeneration:()->Long) {
    constructor(generation:()->Long,allowed:()->Boolean):this(generation,allowed,{0L})
    data class Lease internal constructor(internal val authority:JournalGestureAuthority,internal val generation:Long,
        internal val lifecycleEpoch:Long=0L,internal val sourceGeneration:Long=0L) {
        override fun toString()="JournalGestureLease(REDACTED)"
    }
    @Volatile private var closed=false
    private val lifecycleEpoch=AtomicLong()
    private val publishedEpoch=MutableStateFlow(0L)
    /** Publication of the same authority counter, never a second authorization state. */
    val revision=publishedEpoch.asStateFlow()
    fun invalidate() {
        val next=lifecycleEpoch.incrementAndGet()
        // Concurrent invalidations can finish publication out of order. A stale publisher
        // must not move observers backwards and strand their freshly captured callbacks.
        publishedEpoch.update {maxOf(it,next)}
    }
    fun capture():Lease? {
        val expected=generation()
        val expectedLifecycle=lifecycleEpoch.get()
        val expectedSource=sourceGeneration()
        if(closed || !allowed())return null
        return Lease(this,expected,expectedLifecycle,expectedSource).takeIf {!closed && allowed() && generation()==expected &&
            lifecycleEpoch.get()==expectedLifecycle && sourceGeneration()==expectedSource}
    }
    fun accepts(lease:Lease?):Boolean = lease!=null && lease.authority===this && !closed &&
        allowed() && generation()==lease.generation && lifecycleEpoch.get()==lease.lifecycleEpoch && sourceGeneration()==lease.sourceGeneration
    fun close() {closed=true;invalidate()}
}

internal val LocalJournalGestureAuthority=staticCompositionLocalOf<JournalGestureAuthority?> {null}

/** Lifecycle observation renews gestures even when hiding an unlocked app leaves LockState equal. */
@Composable internal fun journalGestureLease():JournalGestureAuthority.Lease? {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val authority=LocalJournalGestureAuthority.current
    DisposableEffect(lifecycle,authority) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_PAUSE || event==Lifecycle.Event.ON_STOP || event==Lifecycle.Event.ON_DESTROY)
                authority?.invalidate()
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer);authority?.invalidate()}
    }
    val state by lifecycle.currentStateFlow.collectAsState()
    val revision=authority?.revision?.collectAsState()?.value
    // Another host can retire all old gestures on disposal while this host remains
    // RESUMED. Observing the epoch renews this rendering without mutating an old lease.
    // If invalidation raced publication, wait for the observable epoch to catch up.
    return if(state.isAtLeast(Lifecycle.State.RESUMED))authority?.capture()?.takeIf {it.lifecycleEpoch==revision} else null
}

internal data class JournalActionGestures(val confirm:()->Unit,val dismiss:()->Unit,val undo:()->Unit)

/** Values are copied at render time; a queued action never resolves a newer draft or receipt. */
internal fun journalActionGestures(vm:AppModel,draft:ActionDraft?,receipt:JournalUndo?,lease:JournalGestureAuthority.Lease?) =
    JournalActionGestures(
        confirm={draft?.let {vm.confirmCapabilityAction(it,lease)}},
        dismiss={vm.dismissActionDraftFromGesture(draft,receipt,lease)},
        undo={receipt?.let {vm.undoJournalChange(it,lease)}},
    )
