package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Rendered consent gesture, not a backend permission and never saved in a Bundle. */
internal class ConsentSettingsGestures(private val active:()->Boolean,
    private val journal:JournalGestureAuthority?=null) {
    private val epoch=AtomicLong()
    private val closed=AtomicBoolean()
    val revision=MutableStateFlow(0L)
    fun invalidate() {val next=epoch.incrementAndGet();revision.update {maxOf(it,next)}}
    fun close() {closed.set(true);invalidate()}
    fun capture(expected:Any?,current:()->Any?):Lease {
        val captured=epoch.get()
        val journalLease=journal?.capture()
        return Lease {
            !closed.get() && epoch.get()==captured && active() && current()==expected &&
                (journal==null || journal.accepts(journalLease))
        }
    }
    internal class Lease(private val current:()->Boolean) {
        /** Text editing can emit several values in one input event; only its source is fenced. */
        fun <T> repeated(action:(T)->Unit):(T)->Unit={value->if(current())action(value)}
        /** Each rendered control is one-use. A stale closure cannot become fresh after ABA. */
        fun <T> bind(action:(T)->Unit):(T)->Unit {
            val used=AtomicBoolean()
            return {value->if(used.compareAndSet(false,true) && current())action(value)}
        }
        fun bind(action:()->Unit):()->Unit {
            val callback=bind<Unit> {action()}
            return {callback(Unit)}
        }
    }
}

/** Own lifecycle epoch, so nested settings hosts do not invalidate unrelated P4 gestures. */
@Composable internal fun rememberConsentSettingsGestures(expected:Any?,current:()->Any?):ConsentSettingsGestures.Lease {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val journal=LocalJournalGestureAuthority.current
    val authority=remember(lifecycle,journal,expected) {ConsentSettingsGestures(
        {lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)},journal)}
    DisposableEffect(authority,lifecycle) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_PAUSE || event==Lifecycle.Event.ON_STOP || event==Lifecycle.Event.ON_DESTROY)
                authority.invalidate()
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer);authority.close()}
    }
    // Renew after pause/resume or global journal invalidation without reviving old closures.
    val state by lifecycle.currentStateFlow.collectAsState()
    val revision by authority.revision.collectAsState()
    val journalRevision=journal?.revision?.collectAsState()?.value
    return remember(authority,expected,state,revision,journalRevision) {authority.capture(expected,current)}
}

internal fun Snapshot.consentSettingsHead():String?=entries.singleOrNull {
    it.kind=="settings" && it.entity=="preferences" && !it.deleted
}?.id
