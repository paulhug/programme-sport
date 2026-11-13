package com.programmesport.adaptive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** One native-view owner. A current SDK completion may be retained while hidden without publishing UI or sources. */
internal class NativeMapStyleSession<T : Any> {
    class Ticket internal constructor(internal val key: Any)
    private var ticket: Ticket? = null
    private var received: T? = null
    private var retired = false
    var revision by mutableIntStateOf(0)
        private set
    /** Null means the exact request is already in flight or received: resume must not install it twice. */
    fun begin(key: Any): Ticket? {
        if (retired || ticket?.key == key) return null
        return Ticket(key).also {ticket=it;received=null;revision++}
    }
    /** A request has one completion. Duplicate callbacks must not replay camera/style publications. */
    fun receive(request: Ticket, style: T): Boolean {
        if(retired || ticket !== request || received != null)return false
        received=style;revision++
        return true
    }
    fun admits(actualStyle: T, expectedKey: Any? = null): Boolean =
        !retired && received === actualStyle && (expectedKey==null || ticket?.key==expectedKey)
    fun retire() {if(!retired){retired=true;ticket=null;received=null;revision++}}
}
